package dev.coilix.cache

import scala.concurrent.duration.FiniteDuration

/**
 * The settings of one cache, from `coilix.caches.<name>`:
 *
 * ```yaml
 * coilix:
 *   caches:
 *     tokens:
 *       time-to-live: 5m
 *       max-size: 10000
 * ```
 *
 * @param timeToLive
 *   how long a value is kept after it is written, or after it is last read with `refresh-on-access`; no limit when not set
 * @param refreshOnAccess
 *   whether reading a value starts its time to live again
 * @param maxSize
 *   the most values the cache keeps before it removes those used least; no limit when not set
 * @param preferShorter
 *   whether a value with its own time to live keeps it only up to `time-to-live`; otherwise its own time wins
 * @param recordStatistics
 *   whether the cache counts hits, misses, loads and evictions
 */
case class CacheSettings(
  timeToLive:       Option[FiniteDuration] = None,
  refreshOnAccess:  Boolean                = false,
  maxSize:          Option[Int]            = None,
  preferShorter:    Boolean                = true,
  recordStatistics: Boolean                = true
)
