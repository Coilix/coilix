package dev.coilix.keycloak.admin
package model

import dev.coilix.config.valuetype.Secret
import io.circe.Encoder
import io.circe.Json

/**
 * How to pack the key of a client into a key store to download (`KeyStoreConfig`).
 *
 * @param realmCertificate
 *   whether to add the certificate of the realm under `realmAlias`
 * @param keySize
 *   the size of a generated key, in bits
 * @param validity
 *   how long a generated certificate is valid, in years
 */
case class KeyStoreSettings(
  format:           KeyStoreFormat,
  keyAlias:         String,
  keyPassword:      Secret,
  storePassword:    Secret,
  realmCertificate: Boolean        = false,
  realmAlias:       Option[String] = None,
  keySize:          Option[Int]    = None,
  validity:         Option[Int]    = None
)

/** Writes [[dev.coilix.keycloak.admin.model.KeyStoreSettings]] with the passwords in the clear, as Keycloak needs them. */
object KeyStoreSettings {

  /** The fields of `KeyStoreConfig`, without those not set. */
  given Encoder[KeyStoreSettings] = (settings: KeyStoreSettings) =>
    Json.obj(
      "format"           -> Json.fromString(settings.format.label),
      "keyAlias"         -> Json.fromString(settings.keyAlias),
      "keyPassword"      -> Json.fromString(settings.keyPassword.value),
      "storePassword"    -> Json.fromString(settings.storePassword.value),
      "realmCertificate" -> Json.fromBoolean(settings.realmCertificate),
      "realmAlias"       -> settings.realmAlias.fold(Json.Null)(Json.fromString),
      "keySize"          -> settings.keySize.fold(Json.Null)(Json.fromInt),
      "validity"         -> settings.validity.fold(Json.Null)(Json.fromInt)
    )
}
