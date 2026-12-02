package dev.coilix.keycloak.admin
package model

import dev.coilix.config.valuetype.Secret
import io.circe.Encoder
import io.circe.Json

/**
 * A password to set (`CredentialRepresentation` of type `password`). `toString` does not show it.
 *
 * @param value
 *   the password
 * @param temporary
 *   whether the user must change it at the next sign-in
 */
case class PasswordCredential(value: Secret, temporary: Boolean = false)

/** Writes [[dev.coilix.keycloak.admin.model.PasswordCredential]] as Keycloak expects it. */
object PasswordCredential {

  /** Writes the type `password`, the value and `temporary`. */
  given Encoder[PasswordCredential] = (password: PasswordCredential) =>
    Json.obj(
      "type"      -> Json.fromString("password"),
      "value"     -> Json.fromString(password.value.value),
      "temporary" -> Json.fromBoolean(password.temporary)
    )
}
