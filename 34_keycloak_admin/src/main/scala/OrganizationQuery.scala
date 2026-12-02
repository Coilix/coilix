package dev.coilix.keycloak.admin

/**
 * The filters of the organizations of a realm (`GET /organizations`). Filters left empty are not sent.
 *
 * @param search
 *   a part of the name or a domain, or the whole one with `exact`
 * @param attributes
 *   attributes the organizations must have, by name
 * @param identityProvider
 *   the alias of an identity provider linked to the organizations
 */
case class OrganizationQuery(
  search:           Option[String]      = None,
  exact:            Option[Boolean]     = None,
  attributes:       Map[String, String] = Map.empty,
  identityProvider: Option[String]      = None
) {

  /** The filters as query parameters. */
  def parameters: List[(String, Option[String])] =
    List(
      "search"           -> search,
      "exact"            -> exact.map(_.toString),
      "q"                -> Option.when(attributes.nonEmpty)(attributes.toList.sorted.map((name, value) => s"$name:$value").mkString(" ")),
      "identityProvider" -> identityProvider
    )
}
