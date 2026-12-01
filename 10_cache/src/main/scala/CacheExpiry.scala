package dev.coilix.cache

import com.github.benmanes.caffeine.cache.Expiry
import scala.concurrent.duration.FiniteDuration

/**
 * The time to live of each value in a Caffeine cache: the shorter of `time-to-live` and the time of the value with
 * `prefer-shorter`, the time of the value otherwise, and no limit when neither is set. With `refresh-on-access` a read starts
 * the time again.
 *
 * @param settings
 *   the settings of the cache
 * @param timeToLive
 *   the time to live of a value from the value itself
 */
case class CacheExpiry[K, V](settings: CacheSettings, timeToLive: V => Option[FiniteDuration]) extends Expiry[K, V] {

  override def expireAfterCreate(key: K, value: V, currentTime: Long): Long = nanosOf(value)

  override def expireAfterUpdate(key: K, value: V, currentTime: Long, currentDuration: Long): Long = nanosOf(value)

  override def expireAfterRead(key: K, value: V, currentTime: Long, currentDuration: Long): Long =
    if (settings.refreshOnAccess) nanosOf(value) else currentDuration

  /** The time to live of `value` in nanoseconds, `Long.MaxValue` without a limit. */
  def nanosOf(value: V): Long =
    (timeToLive(value), settings.timeToLive) match {
      case (Some(own), Some(global)) => (if (settings.preferShorter) own.min(global) else own).toNanos.max(0)
      case (Some(own), None)         => own.toNanos.max(0)
      case (None, Some(global))      => global.toNanos
      case (None, None)              => Long.MaxValue
    }
}
