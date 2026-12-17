package dev.coilix.elasticsearch

import scala.concurrent.duration.DurationInt
import scala.concurrent.duration.FiniteDuration

/**
 * How a stream of documents reads.
 *
 * @param batchSize
 *   the documents of one request
 * @param keepAlive
 *   how long the cluster keeps the point in time of the stream between two requests
 */
case class ElasticsearchStreamSettings(batchSize: Int = 500, keepAlive: FiniteDuration = 1.minute)
