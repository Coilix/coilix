package dev.coilix.keycloak.admin

import io.circe.ACursor
import io.circe.Json
import io.circe.jawn

/**
 * What Keycloak said about a refused request, read from its error body: the `ErrorRepresentation` of the Admin API
 * (`errorMessage`, `field`, `params`, `errors`) or an OAuth error (`error`, `error_description`). The body itself is never
 * kept, so a token or a password in it cannot reach an error or a log.
 *
 * @param message
 *   the explanation of Keycloak, such as `User exists with same username`
 * @param error
 *   the OAuth error code, such as `invalid_grant`
 * @param fields
 *   the refused fields
 */
case class KeycloakProblem(message: Option[String] = None, error: Option[String] = None, fields: List[FieldProblem] = Nil) {

  /** The message, the error code or `fallback`, followed by the refused fields. */
  def describe(fallback: String): String = {
    val main = message.orElse(error).getOrElse(fallback)
    if (fields.isEmpty) main else s"$main (${fields.map(field => s"${field.field}: ${field.message}").mkString(", ")})"
  }
}

/** Reads [[dev.coilix.keycloak.admin.KeycloakProblem]] from error bodies. */
object KeycloakProblem {

  /** The problem in `body`, or an empty one when it is not JSON. */
  def of(body: String): KeycloakProblem =
    jawn.parse(body).toOption.map(json => read(json.hcursor)).getOrElse(KeycloakProblem())

  private def read(cursor: ACursor): KeycloakProblem =
    KeycloakProblem(
      message = text(cursor, "errorMessage").filter(_ => text(cursor, "field").isEmpty).orElse(text(cursor, "error_description")),
      error   = text(cursor, "error"),
      fields  = fieldOf(cursor).toList ++ cursor.downField("errors").values.toList.flatten.flatMap(json => fieldOf(json.hcursor))
    )

  private def fieldOf(cursor: ACursor): Option[FieldProblem] =
    for {
      field   <- text(cursor, "field")
      message <- text(cursor, "errorMessage")
    } yield FieldProblem(field, message, cursor.downField("params").values.toList.flatten.flatMap(parameter))

  private def parameter(json: Json): Option[String] =
    json.asString.orElse(json.asNumber.map(_.toString)).orElse(json.asBoolean.map(_.toString))

  private def text(cursor: ACursor, name: String): Option[String] =
    cursor.downField(name).as[String].toOption.map(_.trim).filter(_.nonEmpty)
}
