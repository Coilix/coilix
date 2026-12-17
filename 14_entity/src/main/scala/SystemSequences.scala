package dev.coilix.entity

import cats.effect.IO

/** Sequences with the operations of administrators, such as setting a counter after a migration of data. */
trait SystemSequences extends Sequences {

  /**
   * Sets the counter of the sequence in the scope, so the next number is `value + 1`, and drops the numbers that replicas
   * took from it in advance. A lower value than before gives numbers out again.
   */
  def reset(sequence: Sequence, value: Long)(using scope: SequenceScope): IO[Unit]
}
