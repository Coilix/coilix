package dev.coilix.processing

/** Where the work on a shard failed. */
enum FailureStage {

  /** In [[dev.coilix.processing.ProcessorDefinition.prepare]]. */
  case Prepare

  /** In the work of the processor itself, for a [[dev.coilix.processing.StatelessProcessor]] in its `process`. */
  case Process

  /** In [[dev.coilix.processing.StatelessProcessor.acknowledge]], after the element was processed. */
  case Acknowledge

  /**
   * Whether a [[dev.coilix.processing.FailureDecision]] that drops the element, `Skip` or `DeadLetter`, may be taken here.
   *
   * Only a failure of the processing itself may drop the element: dropping it after a failed acknowledgement would take it
   * as done although its source does not know it.
   */
  def allowsLoss: Boolean = this == Process
}
