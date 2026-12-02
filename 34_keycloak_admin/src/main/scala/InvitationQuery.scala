package dev.coilix.keycloak.admin

import dev.coilix.keycloak.admin.model.InvitationStatus
import java.util.Locale

/**
 * The filters of the invitations of an organization (`GET /organizations/{org-id}/invitations`). Filters left empty are not
 * sent.
 *
 * @param search
 *   a part of the e-mail, first or last name
 */
case class InvitationQuery(
  email:     Option[String]           = None,
  firstName: Option[String]           = None,
  lastName:  Option[String]           = None,
  search:    Option[String]           = None,
  status:    Option[InvitationStatus] = None
) {

  /** The filters as query parameters. */
  def parameters: List[(String, Option[String])] =
    List(
      "email"     -> email,
      "firstName" -> firstName,
      "lastName"  -> lastName,
      "search"    -> search,
      "status"    -> status.map(_.toString.toUpperCase(Locale.ROOT))
    )
}
