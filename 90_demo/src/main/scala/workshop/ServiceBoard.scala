package dev.coilix.demo
package workshop

import cats.data.EitherT
import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.annotation.Controller
import dev.coilix.security.Principal
import dev.coilix.web.Response

/**
 * The service board of the workshop, served over HTTP by the endpoints of [[dev.coilix.demo.workshop.ServiceBoardApi]].
 *
 * @param ledger
 *   the open jobs of the shift
 */
@Controller
case class ServiceBoard(ledger: ServiceJobLedger) extends ServiceBoardApi {

  override def openJobs(staff: Principal): IO[String] =
    ledger.open.map(open => s"Open jobs for ${staff.name}:\n${open.mkString("\n")}")

  override def close(job: String): EitherT[IO, ServiceJobError, Response[Nothing]] =
    EitherT(ledger.close(job)).as(Response.noContent)

  override def openingHours(): IO[String] = IO.pure("Mon-Fri 7:00-18:00")
}
