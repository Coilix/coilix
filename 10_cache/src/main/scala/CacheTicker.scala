package dev.coilix.cache

import cats.effect.IO
import com.github.benmanes.caffeine.cache.Ticker
import java.util.concurrent.atomic.AtomicLong

/**
 * The time of a Caffeine cache, taken from the clock of cats-effect.
 *
 * Caffeine reads time synchronously, also on its own threads, so it cannot run `IO.monotonic` itself. Every operation of
 * [[dev.coilix.cache.CaffeineCache]] first calls [[advance]], which moves this ticker to `IO.monotonic`, and Caffeine reads
 * the last time seen. The time never goes back, so concurrent operations that read the clock in another order agree. Under
 * `TestControl` the cache therefore follows the virtual time of the test.
 *
 * @param nanos
 *   the last monotonic time seen, in nanoseconds; an atomic because Caffeine reads it outside `IO`
 */
@SuppressWarnings(Array("dev.coilix.warts.ThreadPrimitives"))
case class CacheTicker(nanos: AtomicLong) extends Ticker {

  override def read(): Long = nanos.get()

  /** Moves the ticker to the monotonic time of cats-effect, unless it already shows a later time. */
  def advance: IO[Unit] =
    IO.monotonic.flatMap(now => IO(nanos.accumulateAndGet(now.toNanos, Math.max)).void)
}

/** Creates tickers. */
object CacheTicker {

  /** A ticker at the current monotonic time of cats-effect. */
  @SuppressWarnings(Array("dev.coilix.warts.ThreadPrimitives"))
  def now: IO[CacheTicker] = IO.monotonic.map(now => CacheTicker(AtomicLong(now.toNanos)))
}
