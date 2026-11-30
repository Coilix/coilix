package dev.coilix.security

/**
 * Who makes a request, as the [[dev.coilix.security.Authenticator]] found out, for example from a Keycloak token.
 *
 * An application that needs its own type of user, with fields such as a privacy level, maps the principal with a
 * [[dev.coilix.security.PrincipalMapper]].
 *
 * @param id
 *   the stable identifier of the user, such as the `sub` claim
 * @param name
 *   the name to show and to log, such as `preferred_username`
 * @param realmRoles
 *   the names of the roles of the realm
 * @param clientRoles
 *   the names of the roles of each client, by client identifier
 * @param scopes
 *   the scopes granted to the token
 * @param locale
 *   the language the user chose, as a BCP 47 tag, if any
 * @param attributes
 *   the other claims as text, for mappers that need them
 */
case class Principal(
  id:          String,
  name:        String,
  realmRoles:  Set[String]              = Set.empty,
  clientRoles: Map[String, Set[String]] = Map.empty,
  scopes:      Set[String]              = Set.empty,
  locale:      Option[String]           = None,
  attributes:  Map[String, String]      = Map.empty
) {

  /** The names of the roles of the client, none when the token has no roles of it. */
  def rolesOf(clientId: String): Set[String] = clientRoles.getOrElse(clientId, Set.empty)
}
