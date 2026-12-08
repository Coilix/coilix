package dev.coilix.cache

/**
 * An open cache in a [[dev.coilix.cache.CacheRegistry]], read synchronously, because metrics read it while they are
 * collected, outside `IO`.
 *
 * @param statistics
 *   the statistics of the cache now
 * @param size
 *   the estimated number of values the cache keeps now
 */
case class RegisteredCache(name: String, recordsStatistics: Boolean, statistics: () => CacheStatistics, size: () => Long)
