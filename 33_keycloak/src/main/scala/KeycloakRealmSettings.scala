package dev.coilix.keycloak

/**
 * The settings of one allowed realm under `coilix.keycloak.realms.<name>`.
 *
 * @param issuer
 *   the exact `iss` claim of the tokens of the realm, such as `https://login.example.com/realms/shop`
 * @param jwksUri
 *   where the public keys of the realm are read: an `http(s):` address, a `classpath:` resource or a `file:` path; without it
 *   the certificates endpoint of the issuer, `<issuer>/protocol/openid-connect/certs`
 * @param audience
 *   when set, a token must name it in its `aud` claim
 * @param introspection
 *   when set, lightweight access tokens of the realm, which have no subject, are completed by token introspection
 */
case class KeycloakRealmSettings(
  issuer:        String,
  jwksUri:       Option[String]                        = None,
  audience:      Option[String]                        = None,
  introspection: Option[KeycloakIntrospectionSettings] = None
)
