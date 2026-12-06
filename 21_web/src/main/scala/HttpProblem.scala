package dev.coilix.web

import dev.coilix.common.i18n.Message
import dev.coilix.common.validation.Violation
import dev.coilix.i18n.Translator
import dev.coilix.security.UserRefusal
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * An error answered in the format of Problem Details (RFC 9457) as `application/problem+json`.
 *
 * The message has a stable code and arguments, so it can be translated, and English text as the default. The code is the key
 * of its text in the message files: [[dev.coilix.web.HttpProblem.response]] answers in the language of the request that the
 * [[dev.coilix.i18n.Translator]] knows, with the messages of the violations translated too.
 *
 * @param status
 *   the status of the response
 * @param code
 *   the stable code of the error, such as `vehicle.not.found`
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

  /** The message of the problem: its code as the key, its arguments and its English text. */
  def text: Message = Message(code, message, arguments)

  /** The response with the problem in English and its `errorId`. */
  def response(errorId: String): HttpResponse = response(errorId, Translator.untranslated, Nil)

  /**
   * The response with the problem and its `errorId`, with the texts in the language that `translator` chooses for `languages`.
   *
   * @param languages
   *   the language tags of the reader, most wanted first, such as those of [[dev.coilix.web.RequestContext.languages]]
   */
  def response(errorId: String, translator: Translator, languages: List[String]): HttpResponse = {
    val locale =
      if (languages.isEmpty) translator.defaultLocale else translator.localeOf(languages.mkString(","))
    HttpResponse
      .bytes(status, "application/problem+json", json(errorId, translator, locale).getBytes(StandardCharsets.UTF_8))
      .withHeader("Content-Language", locale.toLanguageTag)
      .withHeader("Vary", "Accept-Language")
  }

  private def json(errorId: String, translator: Translator, locale: Locale): String = {
    val fields = List(
      "type"      -> HttpProblem.quoted("about:blank"),
      "status"    -> status.code.toString,
      "code"      -> HttpProblem.quoted(code),
      "detail"    -> HttpProblem.quoted(translator.translate(text, locale)),
      "errorId"   -> HttpProblem.quoted(errorId),
      "arguments" -> HttpProblem.objectOf(arguments)
    ) ++ Option.when(violations.nonEmpty)(
      "violations" -> violations.map(violation =>
        HttpProblem.violationOf(violation, translator.translate(violation.text, locale))
      ).mkString("[", ",", "]")
    )
    HttpProblem.fieldsOf(fields)
  }
}

/** The common problems of Coilix and writing problems as JSON. */
object HttpProblem {

  /**
   * The problem with a message, such as one of a [[dev.coilix.common.i18n.MessageCatalog]]: its key is the code.
   *
   * @param status
   *   the status of the response
   * @param text
   *   the message of the problem
   * @param violations
   *   the broken rules of a request that is not valid
   */
  def of(status: Status, text: Message, violations: List[Violation] = Nil): HttpProblem =
    HttpProblem(status, text.key, text.default, text.arguments, violations)

  /** `500` without details of the failure. */
  val internal: HttpProblem = of(Status.InternalServerError, WebMessages.internalError.message)

  /** `500` with the class and message of the failure, for `include-details`. */
  def failure(error: Throwable): HttpProblem = of(Status.InternalServerError, WebMessages.internalFailure(error))

  /** `404` for a path without an endpoint. */
  def notFound(path: String): HttpProblem = of(Status.NotFound, WebMessages.notFound(RequestTarget("", path)))

  /** `405` for a path whose endpoints do not take the method. */
  def methodNotAllowed(method: String, path: String): HttpProblem =
    of(Status.MethodNotAllowed, WebMessages.methodNotAllowed(RequestTarget(method, path)))

  /** `401` for a request without valid credentials. */
  val unauthenticated: HttpProblem = of(Status.Unauthorized, WebMessages.unauthenticated.message)

  /** `503` for credentials that cannot be checked now, for example because the identity provider is down. */
  val authenticationUnavailable: HttpProblem = of(Status.ServiceUnavailable, WebMessages.authenticationUnavailable.message)

  /** `403` for a principal without a role or permission. */
  val forbidden: HttpProblem = of(Status.Forbidden, WebMessages.forbidden.message)

  /** `401`, `403` or `503` with the text of the refusal of a principal mapper. */
  def refused(refusal: UserRefusal): HttpProblem =
    refusal match {
      case UserRefusal.Unauthenticated(text) => of(Status.Unauthorized, text)
      case UserRefusal.Forbidden(text)       => of(Status.Forbidden, text)
      case UserRefusal.Unavailable(text)     => of(Status.ServiceUnavailable, text)
    }

  /** `400` for a required parameter without a value. */
  def missingParameter(name: String): HttpProblem =
    of(Status.BadRequest, WebMessages.missingParameter(ParameterProblem(name, "missing")))

  /** `400` for a parameter whose value is not valid. */
  def badParameter(name: String, reason: String): HttpProblem =
    of(Status.BadRequest, WebMessages.badParameter(ParameterProblem(name, reason)))

  /** `400` for a body that cannot be read. */
  def badBody(reason: String): HttpProblem = of(Status.BadRequest, WebMessages.badBody(BodyProblem(reason)))

  /** `413` for a body larger than `max-body-size`. */
  def bodyTooLarge(settings: WebSettings): HttpProblem = of(Status.PayloadTooLarge, WebMessages.bodyTooLarge(settings))

  /** `400` for a body that breaks its rules. */
  def invalid(violations: List[Violation]): HttpProblem = of(Status.BadRequest, WebMessages.validation.message, violations)

  private def violationOf(violation: Violation, text: String): String =
    fieldsOf(
      List("code" -> quoted(violation.code), "message" -> quoted(text)) ++ violation.path.map(path => "path" -> quoted(path)) ++
        Option.when(violation.arguments.nonEmpty)("arguments" -> objectOf(violation.arguments.toMap))
    )

  private def fieldsOf(fields: List[(String, String)]): String =
    fields.map((name, value) => s"${quoted(name)}:$value").mkString("{", ",", "}")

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
