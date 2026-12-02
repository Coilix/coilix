package dev.coilix.keycloak.admin

import dev.coilix.keycloak.admin.model.MembershipType
import java.util.Locale

/**
 * The filters of the members of an organization (`GET /organizations/{org-id}/members`). Filters left empty are not sent.
 *
 * @param search
 *   a part of the user name, e-mail, first or last name, or the whole one with `exact`
 */
case class MemberQuery(
  search:         Option[String]         = None,
  exact:          Option[Boolean]        = None,
  membershipType: Option[MembershipType] = None
) {

  /** The filters as query parameters. */
  def parameters: List[(String, Option[String])] =
    List(
      "search"         -> search,
      "exact"          -> exact.map(_.toString),
      "membershipType" -> membershipType.map(_.toString.toUpperCase(Locale.ROOT))
    )
}
