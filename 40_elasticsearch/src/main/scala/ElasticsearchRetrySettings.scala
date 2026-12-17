package dev.coilix.elasticsearch

import scala.concurrent.duration.DurationInt
import scala.concurrent.duration.FiniteDuration

/**
 * How a request rejected by a busy cluster, with the status 429 or 503, is sent again: after a delay that doubles from
 * `initialDelay` up to `maxDelay`, with a random part so that replicas do not come back together.
 *
 * @param maxAttempts
 *   the most attempts, the first included
 */
case class ElasticsearchRetrySettings(
  maxAttempts:  Int            = 5,
  initialDelay: FiniteDuration = 100.millis,
  maxDelay:     FiniteDuration = 5.seconds
)
