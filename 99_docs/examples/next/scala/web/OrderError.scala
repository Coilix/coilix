package com.example
package web

import dev.coilix.web.HttpError
import dev.coilix.web.HttpProblem
import dev.coilix.web.Status

enum OrderError extends HttpError {
  case Unknown(id: String)

  override def problem: HttpProblem =
    this match {
      case Unknown(id) => HttpProblem(Status.NotFound, "order.unknown", s"No order $id", Map("id" -> id))
    }
}
