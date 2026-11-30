package dev.coilix.demo
package workshop

import cats.effect.IO
import cats.effect.Ref

/**
 * The board in the workshop that shows the completed fault scans.
 *
 * @param posted
 *   the posted summaries, in order
 */
case class FaultSummaryBoard(posted: Ref[IO, List[FaultSummary]]) {

  /** Posts the summaries. */
  def post(summaries: List[FaultSummary]): IO[Unit] = posted.update(_ ++ summaries)

  /** The posted summaries, in order. */
  def summaries: IO[List[FaultSummary]] = posted.get
}
