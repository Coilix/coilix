package dev.coilix.web

import dev.coilix.common.validation.Violation
import java.nio.charset.StandardCharsets

/**
 * An error answered in the format of Problem Details (RFC 9457) as `application/problem+json`.
 *
 * The message has a stable code and arguments, so it can be translated, and English text as the default.
 *
 * @param status
 *   the status of the response
 * @param code
 *   the stable code of the error, such as `vehicle.not-found`
 * @param message
 *   the English description, the `detail` of the problem
 * @param arguments
 *   the values the message names, by name
 * @param violations
 *   the broken rules of a request that is not valid
 */
case class HttpProblem(
  status:     Status,
  code:       String,
  message:    String,
  arguments:  Map[String, String] = Map.empty,
  violations: List[Violation]     = Nil
) {

  /** The response with the problem, its `errorId` and the language of its text. */
  def response(errorId: String): HttpResponse =
    HttpResponse
      .bytes(status, "application/problem+json", json(errorId).getBytes(StandardCharsets.UTF_8))
      .withHeader("Content-Language", "en")
      .withHeader("Vary", "Accept-Language")

  private def json(errorId: String): String = {
    val fields = List(
      "type"      -> HttpProblem.quoted("about:blank"),
      "status"    -> status.code.toString,
      "code"      -> HttpProblem.quoted(code),
      "detail"    -> HttpProblem.quoted(message),
      "errorId"   -> HttpProblem.quoted(errorId),
      "arguments" -> HttpProblem.objectOf(arguments)
    ) ++ Option.when(violations.nonEmpty)("violations" -> violations.map(HttpProblem.violationOf).mkString("[", ",", "]"))
    fields.map((name, value) => s"${HttpProblem.quoted(name)}:$value").mkString("{", ",", "}")
  }
}

/** The common problems of Coilix and writing problems as JSON. */
object HttpProblem {

  /** `500` without details of the failure. */
  val internal: HttpProblem =
    HttpProblem(Status.InternalServerError, "web.internal-error", "The server failed to answer the request")

  /** `404` for a path without an endpoint. */
  def notFound(path: String): HttpProblem =
    HttpProblem(Status.NotFound, "web.not-found", s"No endpoint serves $path", Map("path" -> path))

  /** `401` for a request without valid credentials. */
  val unauthenticated: HttpProblem =
    HttpProblem(Status.Unauthorized, "web.unauthenticated", "The request needs valid credentials")

  /** `503` for credentials that cannot be checked now, for example because the identity provider is down. */
  val authenticationUnavailable: HttpProblem =
    HttpProblem(Status.ServiceUnavailable, "web.authentication-unavailable", "The credentials cannot be checked now")

  /** `403` for a principal without a role or permission. */
  val forbidden: HttpProblem = HttpProblem(Status.Forbidden, "web.forbidden", "The principal may not call this endpoint")

  /** `400` for a parameter that is missing or not valid. */
  def badParameter(name: String, reason: String): HttpProblem =
    HttpProblem(Status.BadRequest, "web.bad-parameter", s"Parameter $name: $reason", Map("parameter" -> name, "reason" -> reason))

  /** `400` for a body that cannot be read. */
  def badBody(reason: String): HttpProblem =
    HttpProblem(Status.BadRequest, "web.bad-body", s"The body cannot be read: $reason", Map("reason" -> reason))

  /** `400` for a body that breaks its rules. */
  def invalid(violations: List[Violation]): HttpProblem =
    HttpProblem(Status.BadRequest, "web.validation", "The request breaks its rules", violations = violations)

  private def violationOf(violation: Violation): String =
    objectOf(
      Map("code" -> violation.code, "message" -> violation.message) ++ violation.path.map("path" -> _) ++
        Option.when(violation.arguments.nonEmpty)("arguments" -> violation.arguments.mkString(", "))
    )

  private def objectOf(values: Map[String, String]): String =
    values.toList.sortBy(_._1).map((name, value) => s"${quoted(name)}:${quoted(value)}").mkString("{", ",", "}")

  private def quoted(text: String): String = text.flatMap(escaped).mkString("\"", "", "\"")

  private def escaped(character: Char): String =
    character match {
      case '"'                  => "\\\""
      case '\\'                 => "\\\\"
      case '\n'                 => "\\n"
      case '\r'                 => "\\r"
      case '\t'                 => "\\t"
      case other if other < ' ' => f"\\u${other.toInt}%04x"
      case other                => other.toString
    }
}
