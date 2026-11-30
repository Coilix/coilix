package dev.coilix.demo
package workshop

import cats.effect.IO
import dev.coilix.security.Public
import dev.coilix.security.Requires
import dev.coilix.security.RolesAllowed

/** The operations of the service board: the staff reads it, a foreman closes jobs, and anybody sees the opening hours. */
@RolesAllowed(WorkshopRole.Mechanic)
trait ServiceBoardApi {

  /** The open jobs. */
  def openJobs(): IO[List[String]]

  /** Closes a finished job. */
  @Requires(ServiceJobs.Close)
  def close(job: String): IO[Unit]

  /** The opening hours of the workshop. */
  @Public
  def openingHours(): IO[String]
}
