package dev.coilix.processing

/**
 * What a [[dev.coilix.processing.StatelessProcessor]] knows about the element it processes.
 *
 * @param shard
 *   the shard the element belongs to
 * @param elementId
 *   the identifier of the element from [[dev.coilix.processing.StatelessProcessor.elementId]]
 * @param delivery
 *   how many times the element came from its source on this replica, counted from 1; it grows when a restart brings back an
 *   element that failed
 * @param attempt
 *   the attempt of the current step within this delivery, counted from 1; it grows with `Retry` and `Pause`
 */
case class ElementContext(shard: Shard, elementId: String, delivery: Int, attempt: Int) {

  /** The context of the next attempt of the same step. */
  def nextAttempt: ElementContext = copy(attempt = attempt + 1)
}
