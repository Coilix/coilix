package dev.coilix.processing

/** Where the work on a shard failed. */
enum FailureStage {

  /** In [[dev.coilix.processing.ProcessorDefinition.prepare]]. */
  case Prepare

  /** In the work of the processor itself, such as `process` of a [[dev.coilix.processing.StatelessProcessor]] or `step`. */
  case Process

  /** In reading, storing or removing a state of a [[dev.coilix.processing.StatefulProcessor]]. */
  case State

  /** In [[dev.coilix.processing.StatefulProcessor.emit]], after the state was stored. */
  case Emit

  /** In [[dev.coilix.processing.StatefulProcessor.onTick]]. */
  case Tick

  /** In `acknowledge` of the processor, after the element was processed. */
  case Acknowledge

  /**
   * Whether a [[dev.coilix.processing.FailureDecision]] that drops the element, `Skip` or `DeadLetter`, may be taken here.
   *
   * Only a failure of the processing itself may drop the element: dropping it after a failed acknowledgement would take it
   * as done although its source does not know it.
   */
  def allowsLoss: Boolean = this == Process
}
