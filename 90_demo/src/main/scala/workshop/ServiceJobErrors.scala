package dev.coilix.demo
package workshop

import dev.coilix.annotation.Component
import dev.coilix.web.HttpErrorConverter
import dev.coilix.web.HttpProblem
import dev.coilix.web.Status

/** Answers the errors of service jobs, which know nothing of HTTP, as problems of the service board. */
@Component
final class ServiceJobErrors extends HttpErrorConverter[ServiceJobError] {
  override def convert(error: ServiceJobError): Option[HttpProblem] =
    error match {
      case unknown: ServiceJobError.Unknown => Some(HttpProblem.of(Status.NotFound, WorkshopMessages.unknownJob(unknown)))
    }
}
