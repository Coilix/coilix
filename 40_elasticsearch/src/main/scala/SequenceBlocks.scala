package dev.coilix.elasticsearch

import cats.effect.IO
import cats.effect.Ref
import cats.effect.std.AtomicCell
import cats.syntax.all.*

/**
 * The numbers that this replica has taken in advance, by the key of their counter. The numbers of one counter are given out
 * one call at a time, so concurrent calls share a block instead of each taking its own from the cluster.
 */
case class SequenceBlocks(cells: Ref[IO, Map[String, AtomicCell[IO, SequenceBlock]]]) {

  /** The block of the counter, empty at first. */
  def of(counter: String): IO[AtomicCell[IO, SequenceBlock]] =
    cells.get.flatMap(_.get(counter).fold(added(counter))(IO.pure))

  /** Drops the numbers taken in advance from the counter, after the calls that are taking some now. */
  def discard(counter: String): IO[Unit] =
    cells.get.flatMap(_.get(counter).traverse_(_.set(SequenceBlock.empty)))

  private def added(counter: String): IO[AtomicCell[IO, SequenceBlock]] =
    AtomicCell[IO].of(SequenceBlock.empty).flatMap { fresh =>
      cells.modify(current => current.get(counter).fold((current.updated(counter, fresh), fresh))(cell => (current, cell)))
    }
}

/** Creation of blocks. */
object SequenceBlocks {

  /** No numbers taken yet. */
  val create: IO[SequenceBlocks] =
    Ref.of[IO, Map[String, AtomicCell[IO, SequenceBlock]]](Map.empty).map(SequenceBlocks(_))
}
