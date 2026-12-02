package com.example
package keycloak

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.AuthorizationApi
import dev.coilix.keycloak.admin.KeycloakAdminClient
import dev.coilix.keycloak.admin.KeycloakError
import dev.coilix.keycloak.admin.model.AuthorizationResource
import dev.coilix.keycloak.admin.model.AuthorizationScope
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.DecisionEffect
import dev.coilix.keycloak.admin.model.DecisionStrategy
import dev.coilix.keycloak.admin.model.EvaluatedResource
import dev.coilix.keycloak.admin.model.Policy
import dev.coilix.keycloak.admin.model.PolicyEvaluation
import dev.coilix.keycloak.admin.model.PolicyRole
import dev.coilix.keycloak.admin.model.PolicyRule

final class InvoiceAccess(client: KeycloakAdminClient) {
  private def invoices(id: ClientUuid): AuthorizationApi = client.realm("staff").clients.authorization(id)

  def protect(id: ClientUuid): EitherIO[KeycloakError, String] = {
    val authorization = invoices(id)
    for {
      _       <- authorization.scopes.create(AuthorizationScope(name = "view"))
      invoice <-
        authorization.resources.create(
          AuthorizationResource(name = "invoice", uris = List("/invoices/*"), scopes = List(AuthorizationScope(name = "view")))
        )
      _       <- authorization.policies.create(Policy("clerks", PolicyRule.Role(List(PolicyRole("clerk", required = true)))))
      _       <- authorization.permissions.create(
                   Policy(
                     "view invoices",
                     PolicyRule.ScopePermission(List("invoice"), List("view"), policies = List("clerks")),
                     decisionStrategy = DecisionStrategy.Affirmative
                   )
                 )
    } yield invoice.id.getOrElse("")
  }

  def mayView(id: ClientUuid, userId: String, invoice: String): EitherIO[KeycloakError, Boolean] =
    invoices(id).policies
      .evaluate(PolicyEvaluation(userId = Some(userId), resources = List(EvaluatedResource(invoice, List("view")))))
      .map(_.status == DecisionEffect.Permit)
}
