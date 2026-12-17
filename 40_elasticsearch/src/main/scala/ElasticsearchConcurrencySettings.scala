package dev.coilix.elasticsearch

/**
 * How many requests are sent to a cluster at the same time; more wait for a free place. Reads and writes have their own
 * places, so a bulk load does not hold back the reads of users.
 */
case class ElasticsearchConcurrencySettings(reads: Int = 64, writes: Int = 16) {

  /** The reads and writes together. */
  def total: Int = reads + writes
}
