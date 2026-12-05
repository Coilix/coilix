package dev.coilix.demo
package repairs

import cats.effect.IO
import cats.effect.Ref

/** The board on which the workshop posts what happened to its records, in order. */
case class RepairBoard(posted: Ref[IO, List[RepairEvent]]) {

  /** Posts `events`. */
  def post(events: List[RepairEvent]): IO[Unit] = posted.update(_ ++ events)

  /** The posted events. */
  def events: IO[List[RepairEvent]] = posted.get
}

/** Creates the board. */
object RepairBoard {

  /** An empty board. */
  def create: IO[RepairBoard] = Ref.of[IO, List[RepairEvent]](Nil).map(RepairBoard(_))
}
