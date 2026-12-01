package dev.coilix.cache

/**
 * What a cache counted since it was created.
 *
 * @param hits
 *   reads that found a value
 * @param misses
 *   reads that found none
 * @param loadSuccesses
 *   loads of `getOrLoad` that gave a value
 * @param loadFailures
 *   loads of `getOrLoad` that failed
 * @param evictions
 *   values removed because they expired or the cache was full
 */
case class CacheStatistics(hits: Long, misses: Long, loadSuccesses: Long, loadFailures: Long, evictions: Long) {

  /** All reads, hits and misses. */
  def requests: Long = hits + misses

  /** The share of reads that found a value, `0` without reads. */
  def hitRate: Double = if (requests == 0) 0.0 else hits.toDouble / requests
}

/** Statistics of a cache without reads. */
object CacheStatistics {

  /** All counts zero. */
  val empty: CacheStatistics = CacheStatistics(0, 0, 0, 0, 0)
}
