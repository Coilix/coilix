package dev.coilix.demo
package workshop

import cats.effect.IO
import cats.effect.Ref
import cats.syntax.all.*
import dev.coilix.metrics.MetricCounter
import dev.coilix.metrics.Metrics

/**
 * The open service jobs of the shift and their notes, which counts the closed jobs in `workshop_jobs_closed_total`.
 *
 * @param jobs
 *   the open jobs
 * @param notes
 *   the notes of the jobs that have any
 * @param closed
 *   the counter of the closed jobs
 */
case class ServiceJobLedger(jobs: Ref[IO, List[String]], notes: Ref[IO, Map[String, JobNotes]], closed: MetricCounter) {

  /** The open jobs. */
  def open: IO[List[String]] = jobs.get

  /** Closes the job, or tells it is not open. */
  def close(job: String): IO[Either[ServiceJobError, Unit]] =
    jobs.modify(open =>
      if (open.contains(job)) (open.filterNot(_ == job), Right(())) else (open, Left(ServiceJobError.Unknown(job)))
    ).flatTap(result => IO.whenA(result.isRight)(closed.increment()))

  /** The card of an open job with its notes, or tells it is not open. */
  def card(job: String): IO[Either[ServiceJobError, ServiceJobCard]] =
    opened(job).flatMap(_.traverse(_ => notes.get.map(written => ServiceJobCard(job, notesOf(written, job)))))

  /** Applies the change to the notes of an open job and returns the new notes, or tells it is not open. */
  def editNotes(job: String, change: JobNotesChange): IO[Either[ServiceJobError, JobNotes]] =
    opened(job).flatMap(_.traverse(_ => notes.modify(written => edited(written, job, change))))

  /** Writes `event` to the internal note of an open job and returns the notes after it, or tells the job is not open. */
  def record(job: String, event: JobEvent): IO[Either[ServiceJobError, JobNotes]] =
    opened(job).flatMap(_.traverse(_ => notes.modify(written => recorded(written, job, event))))

  private def recorded(written: Map[String, JobNotes], job: String, event: JobEvent): (Map[String, JobNotes], JobNotes) = {
    val current = notesOf(written, job)
    val updated = current.copy(internal = Some(current.internal.fold(event.line)(note => s"$note; ${event.line}")))
    (written.updated(job, updated), updated)
  }

  private def opened(job: String): IO[Either[ServiceJobError, String]] =
    jobs.get.map(open => Either.cond(open.contains(job), job, ServiceJobError.Unknown(job)))

  private def edited(written: Map[String, JobNotes], job: String, change: JobNotesChange): (Map[String, JobNotes], JobNotes) = {
    val updated = change.applyTo(notesOf(written, job))
    (written.updated(job, updated), updated)
  }

  private def notesOf(written: Map[String, JobNotes], job: String): JobNotes = written.getOrElse(job, JobNotes.empty)
}

/** Creates ledgers. */
object ServiceJobLedger {

  /** A ledger of the open `jobs`, without notes, that counts the closed jobs through `metrics`. */
  def of(jobs: List[String], metrics: Metrics): IO[ServiceJobLedger] =
    (IO.ref(jobs), IO.ref(Map.empty[String, JobNotes])).mapN(
      ServiceJobLedger(_, _, metrics.counter("workshop_jobs_closed_total", "Service jobs closed on the board"))
    )
}
