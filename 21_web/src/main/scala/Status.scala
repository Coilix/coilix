package dev.coilix.web

/**
 * The status of an HTTP response.
 *
 * @param code
 *   the code, such as `200`
 */
case class Status(code: Int) {

  /** Whether the status is an error of the client or the server, from `400`. */
  def isError: Boolean = code >= 400
}

/** The common statuses. */
object Status {

  /** `200`: the request succeeded. */
  val Ok: Status = Status(200)

  /** `201`: a resource was created. */
  val Created: Status = Status(201)

  /** `202`: the request was accepted and runs later. */
  val Accepted: Status = Status(202)

  /** `204`: the request succeeded without a body. */
  val NoContent: Status = Status(204)

  /** `400`: the request is not valid. */
  val BadRequest: Status = Status(400)

  /** `401`: the request has no valid credentials. */
  val Unauthorized: Status = Status(401)

  /** `403`: the principal may not do this. */
  val Forbidden: Status = Status(403)

  /** `404`: there is no such resource. */
  val NotFound: Status = Status(404)

  /** `405`: the resource does not allow the method. */
  val MethodNotAllowed: Status = Status(405)

  /** `406`: no media type of the response is acceptable. */
  val NotAcceptable: Status = Status(406)

  /** `409`: the request conflicts with the state of the resource. */
  val Conflict: Status = Status(409)

  /** `413`: the body is too large. */
  val PayloadTooLarge: Status = Status(413)

  /** `422`: the request is well formed but cannot be processed. */
  val UnprocessableContent: Status = Status(422)

  /** `500`: the server failed. */
  val InternalServerError: Status = Status(500)

  /** `503`: the server cannot serve now. */
  val ServiceUnavailable: Status = Status(503)
}
