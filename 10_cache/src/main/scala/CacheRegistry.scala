package dev.coilix.cache

import cats.effect.IO
import cats.effect.Resource
import cats.effect.Unique
import dev.coilix.common.ResourceIO
import java.util.concurrent.atomic.AtomicReference

/**
 * The caches open now, which [[dev.coilix.cache.CaffeineCaches]] registers while their resource is open, so that another
 * module, such as `metrics`, can read their statistics without knowing where they were created.
 *
 * Metrics read the registry while they are collected, in a synchronous callback outside `IO`, so the caches are kept in an
 * `AtomicReference` instead of a `Ref`.
 */
@SuppressWarnings(Array("dev.coilix.warts.ThreadPrimitives"))
case class CacheRegistry(open: AtomicReference[Map[Unique.Token, RegisteredCache]]) {

  /** Keeps `cache` in the registry while the resource is open. */
  def registered(cache: RegisteredCache): ResourceIO[Unit] =
    Resource
      .make(IO.unique.flatTap(token => IO(open.updateAndGet(_.updated(token, cache)))))(token =>
        IO(open.updateAndGet(_.removed(token))).void
      )
      .map(_ => ())

  /** The state of the open caches now, one snapshot for each name, read synchronously. */
  def current: List[CacheSnapshot] =
    open.get.values.toList
      .groupBy(_.name)
      .toList
      .sortBy(_._1)
      .map((name, caches) =>
        CacheSnapshot(
          name,
          caches.map(_.statistics()).foldLeft(CacheStatistics.empty)(_.plus(_)),
          caches.map(_.size()).sum,
          caches.exists(_.recordsStatistics)
        )
      )

  /** The state of the open caches, one snapshot for each name. */
  def snapshot: IO[List[CacheSnapshot]] =
    IO(current)
}

/** Creates the registry. */
@SuppressWarnings(Array("dev.coilix.warts.ThreadPrimitives"))
object CacheRegistry {

  /** A registry without caches. */
  def apply(): CacheRegistry =
    CacheRegistry(AtomicReference(Map.empty))
}
