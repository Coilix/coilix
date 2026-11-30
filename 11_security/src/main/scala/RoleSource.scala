package dev.coilix.security

/** Where the identity provider keeps a [[dev.coilix.security.Role]]. */
enum RoleSource {

  /** A role of the realm, such as `realm_access` of a Keycloak token. */
  case Realm

  /** A role of the client of this application, set with `coilix.security.client-id`, such as `resource_access` of Keycloak. */
  case Client
}
