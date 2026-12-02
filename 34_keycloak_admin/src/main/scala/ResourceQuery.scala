package dev.coilix.keycloak.admin

/**
 * The filters of the resources of a resource server (`GET /resource`). Filters left empty are not sent.
 *
 * @param name
 *   a part of the name, or the whole name with `exactName`
 * @param uri
 *   a path of the resources, or a path matched against their patterns with `matchingUri`
 * @param owner
 *   the name or id of the owner
 * @param type
 *   the type, such as `urn:orders:invoice`
 * @param scope
 *   the name of a scope the resources have
 * @param deep
 *   whether to read the scopes and owners of the resources
 */
case class ResourceQuery(
  name:        Option[String]  = None,
  exactName:   Option[Boolean] = None,
  uri:         Option[String]  = None,
  matchingUri: Option[Boolean] = None,
  owner:       Option[String]  = None,
  `type`:      Option[String]  = None,
  scope:       Option[String]  = None,
  deep:        Option[Boolean] = None
) {

  /** The filters as query parameters. */
  def parameters: List[(String, Option[String])] =
    List(
      "name"        -> name,
      "exactName"   -> exactName.map(_.toString),
      "uri"         -> uri,
      "matchingUri" -> matchingUri.map(_.toString),
      "owner"       -> owner,
      "type"        -> `type`,
      "scope"       -> scope,
      "deep"        -> deep.map(_.toString)
    )
}
