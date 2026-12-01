package dev.coilix.demo
package workshop

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.security.Principal
import dev.coilix.security.Public
import dev.coilix.security.Requires
import dev.coilix.security.RolesAllowed
import dev.coilix.web.Context
import dev.coilix.web.ErrorConverter
import dev.coilix.web.Get
import dev.coilix.web.HttpApi
import dev.coilix.web.HttpEndpoints
import dev.coilix.web.Path
import dev.coilix.web.Post
import dev.coilix.web.Response

/** The HTTP endpoints of the service board: the staff reads it, a foreman closes jobs, and anybody sees the opening hours. */
@HttpApi("/service-board")
@RolesAllowed(WorkshopRole.Mechanic)
trait ServiceBoardApi derives HttpEndpoints {

  /** The open jobs, one per line. */
  @Get("/jobs")
  def openJobs(@Context staff: Principal): IO[String]

  /** Closes a finished job. */
  @Post("/jobs/{job}/close")
  @Requires(ServiceJobs.Close)
  @ErrorConverter[ServiceJobErrors]
  def close(@Path job: String): EitherT[IO, ServiceJobError, Response[Nothing]]

  /** The opening hours of the workshop. */
  @Get("/hours")
  @Public
  def openingHours(): IO[String]
}
