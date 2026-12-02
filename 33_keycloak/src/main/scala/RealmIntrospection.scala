package dev.coilix.keycloak

import dev.coilix.config.valuetype.Secret

/**
 * The introspection endpoint of a realm with the client that asks it.
 *
 * @param uri
 *   the address of the endpoint
 */
case class RealmIntrospection(uri: String, clientId: String, clientSecret: Secret)

/** Builds [[dev.coilix.keycloak.RealmIntrospection]] from the settings of a realm. */
object RealmIntrospection {

  /** The endpoint of `settings`, or the introspection endpoint of `issuer`. */
  def apply(issuer: String, settings: KeycloakIntrospectionSettings): RealmIntrospection =
    RealmIntrospection(settings.uri.getOrElse(endpointOf(issuer)), settings.clientId, settings.clientSecret)

  /** The token introspection endpoint of the OpenID Connect issuer `issuer`. */
  def endpointOf(issuer: String): String = s"${issuer.stripSuffix("/")}/protocol/openid-connect/token/introspect"
}
