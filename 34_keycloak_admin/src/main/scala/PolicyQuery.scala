package dev.coilix.keycloak.admin

import dev.coilix.config.enums.EnumResolver
import dev.coilix.keycloak.admin.model.PolicyType

/**
 * The filters of the policies or permissions of a resource server (`GET /policy`, `GET /permission`). Filters left empty are
 * not sent.
 *
 * @param name
 *   a part of the name
 * @param type
 *   the type, such as `role` or `scope`
 * @param resource
 *   the name or id of a resource the permissions cover
 * @param scope
 *   the name or id of a scope the permissions cover
 * @param owner
 *   the user who owns the policies of user-managed resources
 * @param permission
 *   only permissions when true, only policies when false
 * @param policyId
 *   a policy the permissions depend on
 */
case class PolicyQuery(
  name:         Option[String]     = None,
  `type`:       Option[PolicyType] = None,
  resource:     Option[String]     = None,
  resourceType: Option[String]     = None,
  scope:        Option[String]     = None,
  owner:        Option[String]     = None,
  permission:   Option[Boolean]    = None,
  policyId:     Option[String]     = None
) {

  /** The filters as query parameters. */
  def parameters: List[(String, Option[String])] =
    List(
      "name"         -> name,
      "type"         -> `type`.map(EnumResolver.nameOf),
      "resource"     -> resource,
      "resourceType" -> resourceType,
      "scope"        -> scope,
      "owner"        -> owner,
      "permission"   -> permission.map(_.toString),
      "policyId"     -> policyId
    )
}
