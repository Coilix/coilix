package dev.coilix.keycloak.admin
package model

import dev.coilix.config.valuetype.Secret
import scodec.bits.ByteVector

/**
 * A key store, certificate or key file to upload for a client or an identity provider.
 *
 * @param content
 *   the bytes of the file
 * @param keyAlias
 *   the alias of the key in a key store
 * @param keyPassword
 *   the password of the key in a key store
 * @param storePassword
 *   the password of a key store
 */
case class KeyUpload(
  format:        KeyStoreFormat,
  content:       ByteVector,
  keyAlias:      Option[String] = None,
  keyPassword:   Option[Secret] = None,
  storePassword: Option[Secret] = None
) {

  /** The form fields Keycloak reads besides the file. */
  def fields: List[(String, Option[String])] =
    List(
      "keystoreFormat" -> Some(format.label),
      "keyAlias"       -> keyAlias,
      "keyPassword"    -> keyPassword.map(_.value),
      "storePassword"  -> storePassword.map(_.value)
    )
}
