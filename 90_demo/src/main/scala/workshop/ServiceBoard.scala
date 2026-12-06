package dev.coilix.demo
package workshop

import cats.data.EitherT
import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.annotation.Controller
import dev.coilix.common.EitherIO
import dev.coilix.i18n.Translator
import dev.coilix.web.Response

/**
 * The service board of the workshop, served over HTTP by the endpoints of [[dev.coilix.demo.workshop.ServiceBoardApi]].
 *
 * @param ledger
 *   the open jobs of the shift
 */
@Controller
case class ServiceBoard(ledger: ServiceJobLedger, translator: Translator) extends ServiceBoardApi {

  override def openJobs(staff: WorkshopStaff): IO[String] =
    ledger.open.map(open => s"Open jobs for ${staff.name}${if (staff.foreman) " (foreman)" else ""}:\n${open.mkString("\n")}")

  override def openJobCount(language: Option[String]): IO[String] =
    ledger.open.map(open =>
      translator.translate(
        WorkshopMessages.openJobs(JobCount(open.size)),
        language.fold(translator.defaultLocale)(translator.localeOf)
      )
    )

  override def close(job: String, staff: WorkshopStaff): EitherIO[ServiceJobError, Response[Nothing]] =
    EitherT(ledger.close(job)).as(Response.noContent)

  override def card(job: String): EitherIO[ServiceJobError, Response[ServiceJobCard]] =
    EitherT(ledger.card(job)).map(Response.ok(_))

  override def editNotes(job: String, change: JobNotesChange): EitherIO[ServiceJobError, Response[JobNotes]] =
    EitherT(ledger.editNotes(job, change)).map(Response.ok(_))

  override def recordEvent(job: String, event: JobEvent): EitherIO[ServiceJobError, Response[JobNotes]] =
    EitherT(ledger.record(job, event)).map(Response.ok(_))

  override def openingHours(): IO[String] = IO.pure("Mon-Fri 7:00-18:00")
}
