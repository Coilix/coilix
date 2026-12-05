package dev.coilix.cqrs

import dev.coilix.common.EitherIO

/**
 * Saves the change of a command; the station after the enrichment, skipped for a [[dev.coilix.cqrs.ChangeKind.NoChange]].
 *
 * The writer decides how a deletion is stored, by removing the state or by marking it as removed, and gets the whole outcome,
 * so it can store what the effects still have to do together with the state (an outbox). With a version it saves only over
 * that version and answers [[dev.coilix.cqrs.WriteFailure.Conflict]] otherwise; the line then retries the command.
 */
trait StateWriter[K, B, O[+X] <: Outcome[X], E] {

  /**
   * Saves `change` under `key`.
   *
   * @param expected
   *   the version of the loaded state, `None` for a new state or a store without versions
   */
  def write(key: K, change: Change[B], outcome: O[B], expected: Option[Version]): EitherIO[WriteFailure[E], Unit]
}
