package dev.coilix.cache

/**
 * The state of the open caches of one name: their statistics and the number of values they keep, summed when several open
 * caches share the name.
 *
 * @param recordsStatistics
 *   whether the settings of the cache record statistics; without them the statistics are all zero
 */
case class CacheSnapshot(name: String, statistics: CacheStatistics, size: Long, recordsStatistics: Boolean)
