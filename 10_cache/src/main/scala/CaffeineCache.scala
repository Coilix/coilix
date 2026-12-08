package dev.coilix.cache

import cats.effect.IO
import cats.effect.Outcome
import cats.effect.Resource
import cats.effect.std.Dispatcher
import com.github.benmanes.caffeine.cache.AsyncCache
import com.github.benmanes.caffeine.cache.Caffeine
import com.github.benmanes.caffeine.cache.RemovalCause
import com.github.benmanes.caffeine.cache.RemovalListener
import com.github.benmanes.caffeine.cache.stats.CacheStats
import dev.coilix.annotation.Slf4s
import dev.coilix.common.ResourceIO
import java.util.concurrent.CancellationException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException
import java.util.concurrent.Executor

/**
 * A [[dev.coilix.cache.Cache]] on a Caffeine `AsyncCache`, whose values are futures.
 *
 * `getOrLoad` puts a new future for a missing key in one atomic step, so exactly one call loads the value and the others wait
 * for the same future. Caffeine works on the calling thread (its executor runs tasks in place), and its time comes from the
 * [[dev.coilix.cache.CacheTicker]].
 *
 * @param name
 *   the name of the cache
 * @param cache
 *   the Caffeine cache
 * @param ticker
 *   the time of the cache
 */
case class CaffeineCache[K, V](name: String, cache: AsyncCache[K, V], ticker: CacheTicker) extends Cache[K, V] {

  override def get(key: K): IO[Option[V]] =
    ticker.advance *> IO(Option(cache.getIfPresent(key)).flatMap(CaffeineCache.completed))

  override def getOrLoad(key: K)(load: IO[V]): IO[V] =
    ticker.advance *> IO(CompletableFuture[V]()).flatMap(candidate => joined(key, candidate, load))

  override def put(key: K, value: V): IO[Unit] =
    ticker.advance *> IO(cache.put(key, CompletableFuture.completedFuture(value)))

  override def invalidate(key: K): IO[Unit] =
    ticker.advance *> IO(cache.synchronous().invalidate(key))

  override def invalidateAll: IO[Unit] =
    ticker.advance *> IO(cache.synchronous().invalidateAll())

  override def size: IO[Long] =
    ticker.advance *> IO {
      cache.synchronous().cleanUp()
      cache.synchronous().estimatedSize()
    }

  override def statistics: IO[CacheStatistics] =
    IO(CaffeineCache.statisticsOf(cache.synchronous().stats()))

  private def joined(key: K, candidate: CompletableFuture[V], load: IO[V]): IO[V] =
    IO(cache.get(key, (_: K, _: Executor) => candidate)).flatMap(shared =>
      if (shared.eq(candidate)) loaded(key, candidate, load) else awaited(key, shared, load)
    )

  private def loaded(key: K, candidate: CompletableFuture[V], load: IO[V]): IO[V] =
    load.guaranteeCase {
      case Outcome.Succeeded(value) => value.flatMap(done => ticker.advance *> IO(candidate.complete(done)).void)
      case Outcome.Errored(failure) => IO(dropped(key, candidate, failure))
      case Outcome.Canceled()       => IO(dropped(key, candidate, CancellationException(s"The load of $key in cache $name was canceled")))
    }

  private def awaited(key: K, shared: CompletableFuture[V], load: IO[V]): IO[V] =
    CaffeineCache.result(shared).handleErrorWith {
      case _: CancellationException => getOrLoad(key)(load)
      case failure => IO.raiseError(failure)
    }

  private def dropped(key: K, candidate: CompletableFuture[V], failure: Throwable): Unit = {
    cache.asMap().remove(key, candidate)
    candidate.completeExceptionally(failure)
    ()
  }
}

/** Creates Caffeine caches and reads their futures. */
@Slf4s
object CaffeineCache {

  /**
   * A cache named `name` with `settings` and `options`, kept in `registry` while the resource is open, which stops its
   * listener of removed values when the resource is released.
   */
  def resource[K, V](
    name:     String,
    settings: CacheSettings,
    options:  CacheOptions[K, V],
    registry: CacheRegistry = CacheRegistry()
  ): ResourceIO[Cache[K, V]] =
    for {
      ticker   <- CacheTicker.now.toResource
      listener <- options.onRemoval.fold(Resource.pure[IO, Option[RemovalListener[K, V]]](None))(
                    listenerOf(name, _).map(Some(_))
                  )
      cache     = builder(settings, options, ticker, listener).buildAsync[K, V]()
      _        <- registry.registered(registeredOf(name, settings, cache))
    } yield CaffeineCache[K, V](name, cache, ticker)

  private def builder[K, V](
    settings: CacheSettings,
    options:  CacheOptions[K, V],
    ticker:   CacheTicker,
    listener: Option[RemovalListener[K, V]]
  ): Caffeine[K, V] = {
    val timed   = Caffeine.newBuilder().executor(inPlace).ticker(ticker).expireAfter[K, V](CacheExpiry(settings, options.timeToLive))
    val sized   = settings.maxSize.fold(timed)(max => timed.maximumSize(max.toLong))
    val counted = if (settings.recordStatistics) sized.recordStats() else sized
    listener.fold(counted)(counted.removalListener(_))
  }

  private def registeredOf[K, V](name: String, settings: CacheSettings, cache: AsyncCache[K, V]): RegisteredCache =
    RegisteredCache(
      name,
      settings.recordStatistics,
      () => statisticsOf(cache.synchronous().stats()),
      () => cache.synchronous().estimatedSize()
    )

  private val inPlace: Executor = (task: Runnable) => task.run()

  private def listenerOf[K, V](name: String, onRemoval: (K, V, CacheRemoval) => IO[Unit]): ResourceIO[RemovalListener[K, V]] =
    Dispatcher.sequential[IO].map(dispatcher =>
      (key: K, value: V, cause: RemovalCause) =>
        dispatcher.unsafeRunAndForget(notified(name, onRemoval, key, value, removalOf(cause)))
    )

  private def notified[K, V](
    name:      String,
    onRemoval: (K, V, CacheRemoval) => IO[Unit],
    key:       K,
    value:     V,
    removal:   CacheRemoval
  ): IO[Unit] =
    onRemoval(key, value, removal).handleErrorWith(failure =>
      logF.warn(s"The removal listener of cache $name failed for $key", failure)
    )

  /** The reason of a removal in Caffeine as a [[dev.coilix.cache.CacheRemoval]]. */
  def removalOf(cause: RemovalCause): CacheRemoval =
    cause match {
      case RemovalCause.EXPLICIT  => CacheRemoval.Explicit
      case RemovalCause.REPLACED  => CacheRemoval.Replaced
      case RemovalCause.EXPIRED   => CacheRemoval.Expired
      case RemovalCause.SIZE      => CacheRemoval.Size
      case RemovalCause.COLLECTED => CacheRemoval.Collected
    }

  private def completed[V](future: CompletableFuture[V]): Option[V] =
    Option.when(future.isDone && !future.isCompletedExceptionally && !future.isCancelled)(future.join())

  private def result[V](future: CompletableFuture[V]): IO[V] =
    IO.async_[V](subscribed(future, _))

  private def subscribed[V](future: CompletableFuture[V], callback: Either[Throwable, V] => Unit): Unit = {
    future.whenComplete((value, failure) => callback(Option(failure).map(unwrapped).toLeft(value)))
    ()
  }

  private def unwrapped(failure: Throwable): Throwable =
    failure match {
      case completion: CompletionException => Option(completion.getCause).getOrElse(completion)
      case other => other
    }

  private def statisticsOf(stats: CacheStats): CacheStatistics =
    CacheStatistics(stats.hitCount(), stats.missCount(), stats.loadSuccessCount(), stats.loadFailureCount(), stats.evictionCount())
}
