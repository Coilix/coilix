package com.example
package keycloak

import cats.effect.IO
import dev.coilix.annotation.Service
import dev.coilix.keycloak.admin.KeycloakAdminClients
import dev.coilix.keycloak.admin.KeycloakError
import dev.coilix.keycloak.admin.model.NewUser
import dev.coilix.keycloak.admin.model.RequiredActionAlias
import dev.coilix.keycloak.admin.model.UserId

@Service
final class StaffOnboarding(clients: KeycloakAdminClients) {
  private def staff = clients.client("main").realm("staff")

  def hire(username: String, email: String): IO[Either[String, UserId]] =
    (for {
      id    <- staff.users.create(NewUser(username, email = Some(email), requiredActions = List(RequiredActionAlias.UpdatePassword)))
      clerk <- staff.roles.get("clerk")
      _     <- staff.users.roles(id).grantRealm(List(clerk))
      _     <- staff.users.executeActionsEmail(id, List(RequiredActionAlias.UpdatePassword))
    } yield id).value.flatMap {
      case Left(KeycloakError.Conflict(_, _)) => IO.pure(Left(s"$username or $email is taken"))
      case Left(error)                        => IO.raiseError(error.exception)
      case Right(id)                          => IO.pure(Right(id))
    }
}
