package dev.coilix.cache

import cats.effect.IO
import scala.concurrent.duration.FiniteDuration

/**
 * What a cache does beyond its [[dev.coilix.cache.CacheSettings]], given in code when it is created:
 *
 * ```scala
 * caches.resource[String, Token](
 *   "tokens",
 *   CacheOptions(timeToLive = token => Some(token.expiresIn), onRemoval = (id, _, reason) => logF.debug(s"$id: $reason"))
 * )
 * ```
 *
 * @param timeToLive
 *   the time to live of a value from the value itself, such as the expiry of a token; `None` keeps the time of the settings
 * @param onRemoval
 *   runs when a value leaves the cache; its failures are logged
 */
case class CacheOptions[K, V](
  timeToLive: V => Option[FiniteDuration] = (_: V) => None,
  onRemoval: Option[(K, V, CacheRemoval) => IO[Unit]] = None
) {

  /** These options with the listener `listener` of removed values. */
  def withRemovalListener(listener: (K, V, CacheRemoval) => IO[Unit]): CacheOptions[K, V] = copy(onRemoval = Some(listener))
}
