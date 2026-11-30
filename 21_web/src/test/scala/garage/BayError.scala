package dev.coilix.web
package garage

/** An error that knows its answer. */
enum BayError extends HttpError {
  case Full(bay: Int)

  override def problem: HttpProblem =
    this match {
      case Full(bay) => HttpProblem(Status.Conflict, "garage.bay-full", s"Bay $bay is full", Map("bay" -> bay.toString))
    }
}
