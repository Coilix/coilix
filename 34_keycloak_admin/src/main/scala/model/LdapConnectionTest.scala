package dev.coilix.keycloak.admin
package model

import dev.coilix.config.valuetype.Secret
import io.circe.Encoder
import io.circe.Json

/**
 * A test of the connection to an LDAP server, or of signing in to it, before a federation uses it. `toString` does not show the
 * password.
 *
 * @param action
 *   `testConnection` or `testAuthentication`
 * @param bindCredential
 *   the password of `bindDn`
 * @param componentId
 *   the id of a saved federation, whose stored password Keycloak uses when `bindCredential` is masked
 */
case class LdapConnectionTest(
  action:            String         = "testConnection",
  connectionUrl:     String,
  bindDn:            Option[String] = None,
  bindCredential:    Option[Secret] = None,
  useTruststoreSpi:  Option[String] = None,
  connectionTimeout: Option[String] = None,
  startTls:          Option[String] = None,
  authType:          Option[String] = None,
  componentId:       Option[String] = None
)

/** Writes [[dev.coilix.keycloak.admin.model.LdapConnectionTest]] with its password, as Keycloak expects it. */
object LdapConnectionTest {

  /** Writes the fields that are set, the password included. */
  given Encoder[LdapConnectionTest] = (test: LdapConnectionTest) =>
    Json.fromFields(
      List("action" -> test.action, "connectionUrl" -> test.connectionUrl).map((name, value) => name -> Json.fromString(value)) ++
        List(
          "bindDn"            -> test.bindDn,
          "bindCredential"    -> test.bindCredential.map(_.value),
          "useTruststoreSpi"  -> test.useTruststoreSpi,
          "connectionTimeout" -> test.connectionTimeout,
          "startTls"          -> test.startTls,
          "authType"          -> test.authType,
          "componentId"       -> test.componentId
        ).collect { case (name, Some(value)) => name -> Json.fromString(value) }
    )
}
