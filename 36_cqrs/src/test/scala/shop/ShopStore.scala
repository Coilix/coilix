package dev.coilix.cqrs
package shop

import cats.data.EitherT
import cats.effect.IO
import cats.effect.Ref
import dev.coilix.common.EitherIO

case class ShopStore(
  states:    Ref[IO, Map[String, Loaded[Record]]],
  conflicts: Ref[IO, Int],
  writes:    Ref[IO, List[Change[Record]]]
) extends StateLoader[String, Record, CommandFailure] with StateWriter[String, Record, ShopOutcome, CommandFailure] {

  override def load(key: String): EitherIO[CommandFailure, Option[Loaded[Record]]] = EitherT.liftF(states.get.map(_.get(key)))

  override def write(
    key:      String,
    change:   Change[Record],
    outcome:  ShopOutcome[Record],
    expected: Option[Version]
  ): EitherIO[WriteFailure[CommandFailure], Unit] =
    EitherT(conflicts.modify(left => (math.max(left - 1, 0), left > 0)).flatMap { forced =>
      if (forced) IO.pure(Left(WriteFailure.Conflict)) else stored(key, change, expected)
    })

  def seed(records: Record*): IO[Unit] =
    states.set(records.map(record => record.id -> Loaded(record, Some(Version("1")))).toMap)

  def state(key: String): IO[Option[Record]] = states.get.map(_.get(key).map(_.state))

  private def stored(
    key:      String,
    change:   Change[Record],
    expected: Option[Version]
  ): IO[Either[WriteFailure[CommandFailure], Unit]] =
    states.modify { current =>
      if (current.get(key).flatMap(_.version) != expected) (current, Left(WriteFailure.Conflict))
      else (updated(current, key, change.after, expected), Right(()))
    }.flatTap(result => IO.whenA(result.isRight)(writes.update(_ :+ change)))

  private def updated(
    current:  Map[String, Loaded[Record]],
    key:      String,
    after:    Option[Record],
    expected: Option[Version]
  ): Map[String, Loaded[Record]] =
    after.fold(current - key)(state => current.updated(key, Loaded(state, Some(Version(nextVersion(expected))))))

  private def nextVersion(expected: Option[Version]): String = (expected.fold(0)(_.value.toInt) + 1).toString
}

object ShopStore {
  def create: IO[ShopStore] =
    for {
      states    <- Ref.of[IO, Map[String, Loaded[Record]]](Map.empty)
      conflicts <- Ref.of[IO, Int](0)
      writes    <- Ref.of[IO, List[Change[Record]]](Nil)
    } yield ShopStore(states, conflicts, writes)
}
