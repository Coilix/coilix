package dev.coilix.keycloak.admin

/**
 * The filters of the identity providers of a realm (`GET /identity-provider/instances`). Filters left empty are not sent.
 *
 * @param search
 *   text searched in the aliases, or an exact alias in quotes
 * @param type
 *   `ANY`, `USER_AUTHENTICATION` or `CLIENT_ASSERTION`
 * @param capability
 *   `USER_LINKING` for providers that can link accounts
 * @param realmOnly
 *   whether to leave out the providers of organizations
 * @param briefRepresentation
 *   whether Keycloak leaves out the settings
 */
case class IdentityProviderQuery(
  search:              Option[String]  = None,
  `type`:              Option[String]  = None,
  capability:          Option[String]  = None,
  realmOnly:           Option[Boolean] = None,
  briefRepresentation: Option[Boolean] = None
) {

  /** The filters as query parameters. */
  def parameters: List[(String, Option[String])] =
    List(
      "search"              -> search,
      "type"                -> `type`,
      "capability"          -> capability,
      "realmOnly"           -> realmOnly.map(_.toString),
      "briefRepresentation" -> briefRepresentation.map(_.toString)
    )
}
