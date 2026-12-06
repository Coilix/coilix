package dev.coilix.demo
package workshop

import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.security.Public
import dev.coilix.security.Requires
import dev.coilix.security.RolesAllowed
import dev.coilix.web.Body
import dev.coilix.web.Context
import dev.coilix.web.ErrorConverter
import dev.coilix.web.Get
import dev.coilix.web.Header
import dev.coilix.web.HttpApi
import dev.coilix.web.HttpEndpoints
import dev.coilix.web.Patch
import dev.coilix.web.Path
import dev.coilix.web.Post
import dev.coilix.web.Response
import dev.coilix.web.circe.given

/**
 * The HTTP endpoints of the service board: the staff reads it and edits the notes of jobs, a foreman closes jobs, and anybody
 * sees the opening hours. Cards and notes travel as JSON through the handles of their types.
 */
@HttpApi("/service-board")
@RolesAllowed(WorkshopRole.Mechanic)
trait ServiceBoardApi derives HttpEndpoints {

  /** The open jobs, one per line, for the member of the staff made by [[dev.coilix.demo.workshop.WorkshopStaffMapper]]. */
  @Get("/jobs")
  def openJobs(@Context staff: WorkshopStaff): IO[String]

  /** The number of open jobs in the language of the caller. */
  @Get("/jobs/count")
  def openJobCount(@Header("Accept-Language") language: Option[String]): IO[String]

  /** Closes a finished job, for a foreman or a member of the staff granted to close jobs. */
  @Post("/jobs/{job}/close")
  @Requires(ServiceJobs.Close)
  @ErrorConverter[ServiceJobErrors]
  def close(@Path job: String, @Context staff: WorkshopStaff): EitherIO[ServiceJobError, Response[Nothing]]

  /** The card of an open job as JSON. */
  @Get("/jobs/{job}")
  @Requires(ServiceJobs.Read)
  @ErrorConverter[ServiceJobErrors]
  def card(@Path job: String): EitherIO[ServiceJobError, Response[ServiceJobCard]]

  /** Changes the notes of an open job by the JSON edit in the body and answers the notes after the change. */
  @Patch("/jobs/{job}/notes")
  @Requires(ServiceJobs.Read)
  @ErrorConverter[ServiceJobErrors]
  def editNotes(@Path job: String, @Body change: JobNotesChange): EitherIO[ServiceJobError, Response[JobNotes]]

  /** Writes an event of an open job, read from JSON whose field `type` names it, and answers the notes after it. */
  @Post("/jobs/{job}/events")
  @Requires(ServiceJobs.Read)
  @ErrorConverter[ServiceJobErrors]
  def recordEvent(@Path job: String, @Body event: JobEvent): EitherIO[ServiceJobError, Response[JobNotes]]

  /** The opening hours of the workshop. */
  @Get("/hours")
  @Public
  def openingHours(): IO[String]
}
