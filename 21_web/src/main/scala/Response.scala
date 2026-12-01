package dev.coilix.web

/**
 * The response of an endpoint that controls its status and headers; its body is written by the
 * [[dev.coilix.web.BodyWriter]] of its type.
 *
 * ```scala
 * def register(@Body vin: String): IO[Response[String]] =
 *   registry.add(vin).as(Response.created(vin).withHeader("Location", s"/vehicles/$vin"))
 * ```
 *
 * @param status
 *   the status
 * @param headers
 *   the headers
 * @param body
 *   the body, `None` for a response without one
 */
case class Response[+A](status: Status, headers: Map[String, String], body: Option[A]) {

  /** This response with the header set. */
  def withHeader(name: String, value: String): Response[A] = copy(headers = headers.updated(name.toLowerCase, value))
}

/** Building responses. */
object Response {

  /** `200` with the body. */
  def ok[A](body: A): Response[A] = of(Status.Ok, body)

  /** `201` with the body. */
  def created[A](body: A): Response[A] = of(Status.Created, body)

  /** `204` without a body. */
  val noContent: Response[Nothing] = empty(Status.NoContent)

  /** The status with the body. */
  def of[A](status: Status, body: A): Response[A] = Response(status, Map.empty, Some(body))

  /** The status without a body. */
  def empty(status: Status): Response[Nothing] = Response(status, Map.empty, None)
}
