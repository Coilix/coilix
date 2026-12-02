package dev.coilix.keycloak.admin

import cats.data.EitherT
import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.common.EitherIO
import dev.coilix.config.enums.EnumResolver
import dev.coilix.keycloak.admin.model.AuthorizationResource
import dev.coilix.keycloak.admin.model.AuthorizationScope
import dev.coilix.keycloak.admin.model.Policy
import dev.coilix.keycloak.admin.model.PolicyEvaluation
import dev.coilix.keycloak.admin.model.PolicyEvaluationResult
import dev.coilix.keycloak.admin.model.PolicyProvider
import dev.coilix.keycloak.admin.model.PolicyRule
import dev.coilix.keycloak.admin.model.PolicySummary

/**
 * The policies or the permissions of a resource server (`.../authz/resource-server/policy` or `.../permission`). Both are
 * policies in Keycloak and share the calls; a permission has a rule
 * [[dev.coilix.keycloak.admin.model.PolicyRule.ResourcePermission]] or
 * [[dev.coilix.keycloak.admin.model.PolicyRule.ScopePermission]].
 *
 * @param client
 *   sends the calls
 * @param server
 *   the path of the resource server
 * @param kind
 *   `policy` or `permission`, the segment of the calls
 */
case class PoliciesApi(client: KeycloakAdminClient, server: AdminPath, kind: String) {

  private val policies: AdminPath = server / kind

  /** The policies that match `query`, with their rules as Keycloak keeps them. */
  def list(query: PolicyQuery = PolicyQuery(), page: Page = Page()): EitherIO[KeycloakError, List[PolicySummary]] =
    client
      .send(AdminRequest.read[Option[List[PolicySummary]]](AdminMethod.Get, policies).withQuery(query.parameters*).paged(page))
      .map(_.getOrElse(Nil))

  /** The policy named `name`, if any. */
  def find(name: String): EitherIO[KeycloakError, Option[PolicySummary]] =
    client.send(AdminRequest.read[Option[PolicySummary]](AdminMethod.Get, policies / "search").withQuery("name" -> Some(name)))

  /** Creates `policy` by the type of its rule and returns it with its id. */
  def create(policy: Policy): EitherIO[KeycloakError, Policy] =
    client.send(AdminRequest.read[Policy](AdminMethod.Post, policies / ("type" -> policy.rule.kind)).withJson(policy.copy(id =
      None
    )))

  /**
   * The policy `id` with its whole rule. Keycloak leaves the policies, resources and scopes out of the rule of an aggregate
   * policy and of a permission, so they are read with their own calls.
   */
  def get(id: String): EitherIO[KeycloakError, Policy] =
    summary(id).flatMap(found => typed(EnumResolver.nameOf(found.`type`), id)).flatMap(completed(id, _))

  /** The policy `id` as lists show it. */
  def summary(id: String): EitherIO[KeycloakError, PolicySummary] =
    client.send(AdminRequest.read[PolicySummary](AdminMethod.Get, policy(id)))

  /** Replaces the policy `id` with `changed`, whose rule has the type of the policy. */
  def update(id: String, changed: Policy): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, typedPath(changed.rule.kind, id)).withJson(changed.copy(id = Some(id))))

  /** Deletes the policy `id`. */
  def delete(id: String): EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, policy(id)))

  /** The policies the aggregate policy or the permission `id` decides by. */
  def associatedPolicies(id: String): EitherIO[KeycloakError, List[PolicySummary]] =
    client.send(AdminRequest.read[List[PolicySummary]](AdminMethod.Get, policy(id) / "associatedPolicies"))

  /** The aggregate policies and permissions that decide by the policy `id`. */
  def dependentPolicies(id: String): EitherIO[KeycloakError, List[PolicySummary]] =
    client.send(AdminRequest.read[List[PolicySummary]](AdminMethod.Get, policy(id) / "dependentPolicies"))

  /** The resources the permission `id` covers. */
  def resources(id: String): EitherIO[KeycloakError, List[AuthorizationResource]] =
    client.send(AdminRequest.read[List[AuthorizationResource]](AdminMethod.Get, policy(id) / "resources"))

  /** The scopes the permission `id` covers. */
  def scopes(id: String): EitherIO[KeycloakError, List[AuthorizationScope]] =
    client.send(AdminRequest.read[List[AuthorizationScope]](AdminMethod.Get, policy(id) / "scopes"))

  /** The types of policies, or of permissions, the server can create. */
  def providers: EitherIO[KeycloakError, List[PolicyProvider]] =
    client.send(AdminRequest.read[List[PolicyProvider]](AdminMethod.Get, policies / "providers"))

  /** Evaluates the permissions for the user or client of `evaluation`, as the admin console does. */
  def evaluate(evaluation: PolicyEvaluation): EitherIO[KeycloakError, PolicyEvaluationResult] =
    client.send(AdminRequest.read[PolicyEvaluationResult](AdminMethod.Post, policies / "evaluate").withJson(evaluation))

  private def typed(policyType: String, id: String): EitherIO[KeycloakError, Policy] =
    client.send(AdminRequest.read[Policy](AdminMethod.Get, typedPath(policyType, id)))

  private def completed(id: String, found: Policy): EitherIO[KeycloakError, Policy] =
    found.rule match {
      case _:          PolicyRule.Aggregate          => associated(id).map(ids => found.copy(rule = PolicyRule.Aggregate(ids)))
      case permission: PolicyRule.ResourcePermission => resourcePermission(id, found, permission)
      case permission: PolicyRule.ScopePermission    => scopePermission(id, found, permission)
      case _ => EitherT.rightT[IO, KeycloakError](found)
    }

  private def resourcePermission(id: String, found: Policy, rule: PolicyRule.ResourcePermission): EitherIO[KeycloakError, Policy] =
    (associated(id), resourceIds(id)).mapN((ids, resources) => found.copy(rule = rule.copy(resources = resources, policies = ids)))

  private def scopePermission(id: String, found: Policy, rule: PolicyRule.ScopePermission): EitherIO[KeycloakError, Policy] =
    (associated(id), resourceIds(id), scopes(id).map(_.flatMap(_.id))).mapN((ids, resources, scopeIds) =>
      found.copy(rule = rule.copy(resources = resources, scopes = scopeIds, policies = ids))
    )

  private def associated(id: String): EitherIO[KeycloakError, List[String]] = associatedPolicies(id).map(_.flatMap(_.id))

  private def resourceIds(id: String): EitherIO[KeycloakError, List[String]] = resources(id).map(_.flatMap(_.id))

  private def policy(id: String): AdminPath = policies / ("policy-id" -> id)

  private def typedPath(policyType: String, id: String): AdminPath = policies / ("type" -> policyType) / ("policy-id" -> id)
}
