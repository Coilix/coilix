package dev.coilix.processing

import cats.effect.IO
import dev.coilix.common.CoilixException

/**
 * Ends the work of a [[dev.coilix.processing.StatelessProcessor]] after the decision `Restart` or `Stop` for a failed element,
 * so the worker reports the original error at its stage.
 *
 * @param stage
 *   where the element failed
 * @param error
 *   the failure of the element
 * @param halt
 *   whether the shard stops as `Failed` instead of restarting
 */
private[processing] final class ElementFailedException(val stage: FailureStage, val error: Throwable, val halt: Boolean)
    extends CoilixException(s"Element failed at stage $stage: ${error.getMessage}") {

  /** Reports the failure to the manager. */
  def report(events: WorkerEvents): IO[Unit] =
    if (halt) events.halted(stage, error) else events.crashed(stage, error)
}
