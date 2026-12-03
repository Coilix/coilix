package dev.coilix.processing

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/** Where the work on a shard failed, named in lower case in the configuration, such as `acknowledge`. */
@Enumerated(ignoreCase = true)
enum FailureStage {

  /** In [[dev.coilix.processing.ProcessorDefinition.prepare]]. */
  @EnumName("prepare") case Prepare

  /** In the work of the processor itself, such as `process` of a [[dev.coilix.processing.StatelessProcessor]] or `step`. */
  @EnumName("process") case Process

  /** In reading, storing or removing a state of a [[dev.coilix.processing.StatefulProcessor]]. */
  @EnumName("state") case State

  /** In [[dev.coilix.processing.StatefulProcessor.emit]], after the state was stored. */
  @EnumName("emit") case Emit

  /** In [[dev.coilix.processing.StatefulProcessor.onTick]]. */
  @EnumName("tick") case Tick

  /** In `acknowledge` of the processor, after the element was processed. */
  @EnumName("acknowledge") case Acknowledge

  /**
   * Whether a [[dev.coilix.processing.FailureDecision]] that drops the element, `Skip` or `DeadLetter`, may be taken here.
   *
   * Only a failure of the processing itself may drop the element: dropping it after a failed acknowledgement would take it
   * as done although its source does not know it.
   */
  def allowsLoss: Boolean = this == Process
}
