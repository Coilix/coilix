package dev.coilix.keycloak.admin

/**
 * The filters of a group search (`GET /groups` and `GET /groups/{group-id}/children`). Filters left empty are not sent.
 *
 * @param search
 *   text searched in the group names
 * @param exact
 *   whether `search` must match a name exactly
 * @param attributes
 *   attribute values the group must have, sent as `q=name:value ...`; only for top groups
 * @param populateHierarchy
 *   whether the matching subgroups come with their parents; only for top groups
 * @param subGroupsCount
 *   whether each group comes with `subGroupCount`
 * @param briefRepresentation
 *   whether Keycloak leaves out the attributes and roles
 */
case class GroupQuery(
  search:              Option[String]      = None,
  exact:               Option[Boolean]     = None,
  attributes:          Map[String, String] = Map.empty,
  populateHierarchy:   Option[Boolean]     = None,
  subGroupsCount:      Option[Boolean]     = None,
  briefRepresentation: Option[Boolean]     = None
) {

  /** The filters as query parameters. */
  def parameters: List[(String, Option[String])] =
    List(
      "search"              -> search,
      "exact"               -> exact.map(_.toString),
      "q"                   -> Option.when(attributes.nonEmpty)(attributes.toList.sorted.map((name, value) => s"$name:$value").mkString(" ")),
      "populateHierarchy"   -> populateHierarchy.map(_.toString),
      "subGroupsCount"      -> subGroupsCount.map(_.toString),
      "briefRepresentation" -> briefRepresentation.map(_.toString)
    )
}
