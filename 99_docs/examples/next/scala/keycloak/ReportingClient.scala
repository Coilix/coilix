package com.example
package keycloak

import dev.coilix.common.EitherIO
import dev.coilix.config.valuetype.Secret
import dev.coilix.keycloak.admin.KeycloakAdminClient
import dev.coilix.keycloak.admin.KeycloakError
import dev.coilix.keycloak.admin.model.NewClient
import dev.coilix.keycloak.admin.model.NewClientScope
import dev.coilix.keycloak.admin.model.ProtocolMapper

final class ReportingClient(client: KeycloakAdminClient) {
  private val staff = client.realm("staff")

  private val plant = ProtocolMapper(
    name           = "plant",
    protocolMapper = "oidc-usermodel-attribute-mapper",
    config         = Map("user.attribute" -> "plant", "claim.name" -> "plant", "access.token.claim" -> "true")
  )

  def register(): EitherIO[KeycloakError, Secret] =
    for {
      scope  <- staff.clientScopes.create(NewClientScope("plant", protocolMappers = List(plant)))
      id     <- staff.clients.create(NewClient("reporting", publicClient = Some(false), serviceAccountsEnabled = Some(true)))
      _      <- staff.clients.addDefaultScope(id, scope)
      viewer <- staff.roles.get("report-viewer")
      robot  <- staff.clients.serviceAccount(id)
      _      <- staff.users.roles(robot.id).grantRealm(List(viewer))
      secret <- staff.clients.secret(id)
    } yield secret.value
}
