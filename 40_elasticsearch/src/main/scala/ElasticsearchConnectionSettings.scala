package dev.coilix.elasticsearch

import scala.concurrent.duration.DurationInt
import scala.concurrent.duration.FiniteDuration

/**
 * The pool of connections to a cluster.
 *
 * @param maxTotal
 *   the most open connections, at least the reads and writes of [[dev.coilix.elasticsearch.ElasticsearchConcurrencySettings]]
 * @param maxPerNode
 *   the most open connections to one node
 * @param idleTimeout
 *   how long an unused connection stays open
 */
case class ElasticsearchConnectionSettings(maxTotal: Int = 100, maxPerNode: Int = 100, idleTimeout: FiniteDuration = 60.seconds)
