package dev.coilix.entity

import cats.data.NonEmptyList
import cats.effect.IO

/**
 * Gives out the numbers of [[dev.coilix.entity.Sequence]]s from counters kept in the store. A sequence that needs a tenant
 * or an organization fails the `IO` with an `IllegalArgumentException` when the scope does not give it.
 */
trait Sequences {

  /** The next number of the sequence in the scope. */
  def next(sequence: Sequence)(using scope: SequenceScope): IO[Long]

  /** The next `count` numbers of the sequence in the scope, taken at once. */
  def nextBatch(sequence: Sequence, count: Int)(using scope: SequenceScope): IO[NonEmptyList[Long]]

  /** The last number given out by the store in the scope, or `None` before the first. */
  def current(sequence: Sequence)(using scope: SequenceScope): IO[Option[Long]]
}
