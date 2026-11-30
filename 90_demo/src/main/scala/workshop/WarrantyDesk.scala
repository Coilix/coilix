package dev.coilix.demo
package workshop

import cats.effect.IO
import cats.effect.Ref
import dev.coilix.processing.DeadLetterBrowser

/**
 * The approved warranty claims, and the rejected ones read from the dead letters of
 * [[dev.coilix.demo.workshop.WarrantyClaimReview]].
 *
 * @param approved
 *   the identifiers of the approved claims, in order
 * @param deadLetters
 *   the dead letters of the processors
 */
case class WarrantyDesk(approved: Ref[IO, List[String]], deadLetters: DeadLetterBrowser) {

  /** Approves the claim. */
  def approve(claim: WarrantyClaim): IO[Unit] = approved.update(_ :+ claim.id)

  /** The identifiers of the approved claims, in order. */
  def approvedClaims: IO[List[String]] = approved.get

  /** The rejected claims with the reason, newest first. */
  def rejectedClaims: IO[List[String]] =
    deadLetters
      .list(WorkshopProcessor.WarrantyClaimReview, 10)
      .map(_.map(letter => s"${letter.elementId}: ${letter.failure.message}"))
}
