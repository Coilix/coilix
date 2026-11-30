package dev.coilix.demo
package workshop

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.processing.ProcessingHealth
import dev.coilix.processing.ProcessorError
import dev.coilix.processing.ProcessorManager

/**
 * Closes the service bays for maintenance: the check-in of vehicles is paused through the
 * [[dev.coilix.processing.ProcessorManager]] without losing the vehicles it has already read, and the health of the processors
 * says so until the bays open again.
 *
 * @param processors
 *   the manager of the background processors
 */
case class BayMaintenance(processors: ProcessorManager) {

  /** Pauses the check-in and returns the health of the processors meanwhile. */
  def closeBays: EitherT[IO, ProcessorError, ProcessingHealth] =
    processors.pause(WorkshopProcessor.VehicleCheckIn).semiflatMap(_ => processors.health)

  /** Resumes the check-in. */
  def openBays: EitherT[IO, ProcessorError, Unit] = processors.resume(WorkshopProcessor.VehicleCheckIn)
}
