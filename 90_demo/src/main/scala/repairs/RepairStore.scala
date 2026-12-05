package dev.coilix.demo
package repairs

import cats.data.EitherT
import cats.effect.IO
import cats.effect.Ref
import cats.syntax.all.*
import dev.coilix.common.EitherIO
import dev.coilix.cqrs.Change
import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.Loaded
import dev.coilix.cqrs.StateLoader
import dev.coilix.cqrs.StateWriter
import dev.coilix.cqrs.Version
import dev.coilix.cqrs.WriteFailure

/**
 * The records of the workshop in memory, each with a version that grows with every save; a save over another version is a
 * conflict, which the command line retries.
 *
 * @param interference
 *   how many of the next saves another replica of the workshop wins, to show the retries after a conflict
 */
case class RepairStore(records: Ref[IO, Map[String, Loaded[WorkshopRecord]]], interference: Ref[IO, Int])
    extends StateLoader[String, WorkshopRecord, CommandFailure]
    with StateWriter[String, WorkshopRecord, RepairOutcome, CommandFailure] {

  override def load(key: String): EitherIO[CommandFailure, Option[Loaded[WorkshopRecord]]] =
    EitherT.liftF(records.get.map(_.get(key)))

  override def write(
    key:      String,
    change:   Change[WorkshopRecord],
    outcome:  RepairOutcome[WorkshopRecord],
    expected: Option[Version]
  ): EitherIO[WriteFailure[CommandFailure], Unit] =
    EitherT(interference.modify(left => (math.max(left - 1, 0), left > 0)).flatMap { lost =>
      if (lost) IO.pure(Left(WriteFailure.Conflict)) else saved(key, change.after, expected)
    })

  /** The record under `key`. */
  def find(key: String): IO[Option[WorkshopRecord]] = records.get.map(_.get(key).map(_.state))

  /** Lets another replica win the next `saves` saves. */
  def interfere(saves: Int): IO[Unit] = interference.set(saves)

  private def saved(
    key:      String,
    after:    Option[WorkshopRecord],
    expected: Option[Version]
  ): IO[Either[WriteFailure[CommandFailure], Unit]] =
    records.modify { current =>
      if (current.get(key).flatMap(_.version) != expected) (current, Left(WriteFailure.Conflict))
      else (after.fold(current - key)(record => current.updated(key, Loaded(record, Some(next(expected))))), Right(()))
    }

  private def next(expected: Option[Version]): Version = Version((expected.fold(0L)(_.value.toLong) + 1).toString)
}

/** Creates the store. */
object RepairStore {

  /** An empty store. */
  def create: IO[RepairStore] =
    (Ref.of[IO, Map[String, Loaded[WorkshopRecord]]](Map.empty), Ref.of[IO, Int](0)).mapN(RepairStore(_, _))
}
