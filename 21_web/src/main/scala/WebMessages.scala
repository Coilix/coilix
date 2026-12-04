package dev.coilix.web

import dev.coilix.annotation.Registered
import dev.coilix.common.i18n.MessageCatalog
import dev.coilix.common.i18n.MessageTemplate
import dev.coilix.common.i18n.MessageText

/** The messages of the problems that Coilix answers itself, with keys under `coilix.web`. */
@Registered
object WebMessages extends MessageCatalog("coilix.web") {

  /** The request failed with an unexpected error. */
  val internalError: MessageText = MessageText("The server failed to answer the request")

  /** The request failed with an unexpected error, shown with its details when `include-details` is on. */
  val internalFailure: MessageTemplate[Throwable] =
    MessageTemplate[Throwable]("The server failed to answer the request: %s")(_.toString)

  /** No endpoint serves the path. */
  val notFound: MessageTemplate[RequestTarget] = MessageTemplate[RequestTarget]("No endpoint serves %s")(_.path)

  /** Endpoints serve the path, but not with the method. */
  val methodNotAllowed: MessageTemplate[RequestTarget] =
    MessageTemplate[RequestTarget]("%s does not allow %s")(_.path, _.method)

  /** The request has no valid credentials. */
  val unauthenticated: MessageText = MessageText("The request needs valid credentials")

  /** The credentials cannot be checked now. */
  val authenticationUnavailable: MessageText = MessageText("The credentials cannot be checked now")

  /** The principal lacks the roles or permissions of the endpoint. */
  val forbidden: MessageText = MessageText("The principal may not call this endpoint")

  /** A required parameter has no value. */
  val missingParameter: MessageTemplate[ParameterProblem] =
    MessageTemplate[ParameterProblem]("Parameter %s is missing")(_.parameter)

  /** The value of a parameter cannot be read. */
  val badParameter: MessageTemplate[ParameterProblem] =
    MessageTemplate[ParameterProblem]("Parameter %s: %s")(_.parameter, _.reason)

  /** The body cannot be read. */
  val badBody: MessageTemplate[BodyProblem] = MessageTemplate[BodyProblem]("The body cannot be read: %s")(_.reason)

  /** The body is larger than the limit. */
  val bodyTooLarge: MessageTemplate[WebSettings] =
    MessageTemplate[WebSettings]("The body is larger than %s bytes")(_.maxBodySize.toString)

  /** The request breaks rules of validation, listed in its violations. */
  val validation: MessageText = MessageText("The request breaks its rules")
}
