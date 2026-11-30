package dev.coilix.demo
package workshop

import cats.effect.IO
import dev.coilix.processing.Concurrency
import dev.coilix.processing.ElementContext
import dev.coilix.processing.ErrorClass
import dev.coilix.processing.FailureDecision
import dev.coilix.processing.FailureHandling
import dev.coilix.processing.Shard
import dev.coilix.processing.StatelessProcessor
import dev.coilix.processing.annotation.Processor
import fs2.Stream

/**
 * Reviews a warranty claim for every fault code of the fleet and approves it at the
 * [[dev.coilix.demo.workshop.WarrantyDesk]], up to four claims at once but one at a time for each vehicle.
 *
 * Chassis faults, whose codes start with `C`, are not covered: their claims fail with
 * [[dev.coilix.demo.workshop.ClaimRejectedException]], which `application.yaml` lists as a permanent error class, so they go
 * to dead letters, while the other claims are approved. The configuration also sends a claim that fails on its third
 * delivery to dead letters, instead of stopping the shard on the fifth.
 *
 * @param properties
 *   the fleet of the workshop
 * @param desk
 *   the desk that keeps the approved claims
 */
@Processor
case class WarrantyClaimReview(properties: WorkshopProperties, desk: WarrantyDesk) extends StatelessProcessor[WarrantyClaim] {

  override val id: WorkshopProcessor = WorkshopProcessor.WarrantyClaimReview

  override def source(shard: Shard): Stream[IO, WarrantyClaim] =
    Stream.emits(
      for {
        vehicle <- properties.vehicles
        module  <- vehicle.modules
        fault   <- module.faults
      } yield WarrantyClaim(vehicle.vin, fault)
    )

  override def process(claim: WarrantyClaim, context: ElementContext): IO[Unit] =
    IO.raiseWhen(claim.faultCode.startsWith("C"))(ClaimRejectedException(claim, "chassis faults are not covered")) *>
      desk.approve(claim)

  override def elementId(claim: WarrantyClaim): String = claim.id

  override def concurrency: Concurrency[WarrantyClaim] = Concurrency.perKey(4)(_.vin.value)

  override def failures: FailureHandling = FailureHandling.on(ErrorClass.Permanent)(FailureDecision.DeadLetter)
}
