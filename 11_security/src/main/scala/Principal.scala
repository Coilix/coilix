package dev.coilix.security

/**
 * Who makes a request, as the [[dev.coilix.security.Authenticator]] found out from the credentials, whatever the identity
 * provider: a token of an OpenID Connect provider such as Keycloak, a key of a service, a user of the application's own
 * store.
 *
 * The provider puts every role it grants the user into [[dev.coilix.security.Principal.roles]], by the names the
 * [[dev.coilix.security.Role]] objects of the application have. What else it knows goes to
 * [[dev.coilix.security.Principal.attributes]]. An application that needs its own type of user maps the principal with a
 * [[dev.coilix.security.PrincipalMapper]].
 *
 * @param id
 *   the stable identifier of the user in the provider
 * @param name
 *   the name to show and to log
 * @param roles
 *   the names of the roles the provider grants
 * @param locale
 *   the language the user chose, as a BCP 47 tag, if any
 * @param attributes
 *   the other facts of the provider as text, for mappers and permission resolvers that need them
 */
case class Principal(
  id:         String,
  name:       String,
  roles:      Set[String]         = Set.empty,
  locale:     Option[String]      = None,
  attributes: Map[String, String] = Map.empty
) {

  /** The attribute `name`, if the provider gave it. */
  def attribute(name: String): Option[String] = attributes.get(name)
}
