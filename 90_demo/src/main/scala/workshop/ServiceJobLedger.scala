package dev.coilix.demo
package workshop

import cats.effect.IO
import cats.effect.Ref

/**
 * The open service jobs of the shift.
 *
 * @param jobs
 *   the open jobs
 */
case class ServiceJobLedger(jobs: Ref[IO, List[String]]) {

  /** The open jobs. */
  def open: IO[List[String]] = jobs.get

  /** Closes the job, or tells it is not open. */
  def close(job: String): IO[Either[ServiceJobError, Unit]] =
    jobs.modify(open =>
      if (open.contains(job)) (open.filterNot(_ == job), Right(())) else (open, Left(ServiceJobError.Unknown(job)))
    )
}
