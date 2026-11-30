package dev.coilix.processing

import java.time.Instant

/**
 * An element sent to the [[dev.coilix.processing.DeadLetterQueue]] by the decision
 * [[dev.coilix.processing.FailureDecision.DeadLetter]].
 *
 * @param processor
 *   the processor that failed on the element
 * @param shard
 *   the shard of the element
 * @param elementId
 *   the identifier of the element from [[dev.coilix.processing.StatelessProcessor.elementId]]
 * @param value
 *   the element
 * @param failure
 *   the last failure, with its stage
 * @param attempts
 *   the attempts of the failed step in the last delivery
 * @param deliveries
 *   how many times the element came from its source
 */
case class DeadLetterEntry[+A](
  processor:  ProcessorId,
  shard:      Int,
  elementId:  String,
  value:      A,
  failure:    FailureInfo,
  attempts:   Int,
  deliveries: Int
) {

  /** When the element was sent to the queue. */
  def failedAt: Instant = failure.at
}
