package com.example
package keycloak

import cats.syntax.all.*
import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.KeycloakAdminClient
import dev.coilix.keycloak.admin.KeycloakError
import dev.coilix.keycloak.admin.model.AuthenticationRequirement
import dev.coilix.keycloak.admin.model.IdentityProvider
import dev.coilix.keycloak.admin.model.IdentityProviderMapper
import dev.coilix.keycloak.admin.model.RealmChange

final class CorporateSignIn(client: KeycloakAdminClient) {
  private val staff = client.realm("staff")

  private val plant =
    IdentityProviderMapper(
      name                   = "plant",
      identityProviderAlias  = "corp",
      identityProviderMapper = "oidc-user-attribute-idp-mapper",
      config                 = Map("claim" -> "plant", "user.attribute" -> "plant")
    )

  def enable(clientSecret: String): EitherIO[KeycloakError, Unit] =
    for {
      discovered <- staff.identityProviders.importConfig("oidc", "https://corp.example.com/.well-known/openid-configuration")
      settings    = discovered ++ Map("clientId" -> "staff", "clientSecret" -> clientSecret)
      _          <- staff.identityProviders.create(IdentityProvider("corp", "oidc", trustEmail = true, config = settings))
      _          <- staff.identityProviders.createMapper(plant)
      _          <- staff.authentication.copyFlow("browser", "browser with otp")
      otp        <- staff.authentication.addExecution("browser with otp", "auth-otp-form")
      executions <- staff.authentication.executions("browser with otp")
      required    = executions.find(_.id == otp).map(_.copy(requirement = Some(AuthenticationRequirement.Required)))
      _          <- required.traverse(staff.authentication.updateExecution("browser with otp", _))
      _          <- staff.update(RealmChange(browserFlow = Some("browser with otp")))
    } yield ()
}
