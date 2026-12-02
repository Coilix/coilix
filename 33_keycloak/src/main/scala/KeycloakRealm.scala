package dev.coilix.keycloak

/**
 * An allowed realm with the address of its keys resolved.
 *
 * @param name
 *   the name of the realm in `coilix.keycloak.realms`
 * @param issuer
 *   the exact `iss` claim of its tokens
 * @param jwksUri
 *   where its public keys are read
 * @param audience
 *   the audience its tokens must name, if any
 * @param introspection
 *   where its lightweight access tokens are introspected, if anywhere
 */
case class KeycloakRealm(
  name:          String,
  issuer:        String,
  jwksUri:       String,
  audience:      Option[String],
  introspection: Option[RealmIntrospection] = None
)

/** Builds [[dev.coilix.keycloak.KeycloakRealm]] from the settings. */
object KeycloakRealm {

  /** The realm `name` with the keys at `settings.jwksUri`, or at the certificates endpoint of its issuer. */
  def apply(name: String, settings: KeycloakRealmSettings): KeycloakRealm =
    KeycloakRealm(
      name,
      settings.issuer,
      settings.jwksUri.getOrElse(certificatesOf(settings.issuer)),
      settings.audience,
      settings.introspection.map(RealmIntrospection(settings.issuer, _))
    )

  /** The certificates endpoint of the OpenID Connect issuer `issuer`. */
  def certificatesOf(issuer: String): String = s"${issuer.stripSuffix("/")}/protocol/openid-connect/certs"
}
