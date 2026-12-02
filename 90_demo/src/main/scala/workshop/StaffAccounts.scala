package dev.coilix.demo
package workshop

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.annotation.Service
import dev.coilix.keycloak.admin.KeycloakAdminClients
import dev.coilix.keycloak.admin.KeycloakError
import dev.coilix.keycloak.admin.RealmApi
import dev.coilix.keycloak.admin.model.NewUser
import dev.coilix.keycloak.admin.model.UserId

/**
 * Opens the Keycloak accounts of new staff in the realm `northside` through the Admin API client `northside`: creates the user,
 * grants the realm role of the workshop and e-mails the link that sets the password and verifies the e-mail.
 *
 * @param clients
 *   the Admin API clients of the application
 */
@Service
case class StaffAccounts(clients: KeycloakAdminClients) {

  private def northside: RealmApi = clients.client("northside").realm("northside")

  /** Opens the account `username` with `email` and grants it `role`; `Conflict` when the name or e-mail is taken. */
  def hire(username: String, email: String, role: WorkshopRole): EitherT[IO, KeycloakError, UserId] =
    for {
      id      <- northside.users.create(NewUser(username, email = Some(email), requiredActions = StaffAccounts.FirstSignIn))
      granted <- northside.roles.get(role.name)
      _       <- northside.users.roles(id).grantRealm(List(granted))
      _       <- northside.users.executeActionsEmail(id, StaffAccounts.FirstSignIn, clientId = Some("workshop-board"))
    } yield id
}

/** The actions of the first sign-in of new staff. */
object StaffAccounts {

  /** Set a password and verify the e-mail. */
  val FirstSignIn: List[String] = List("UPDATE_PASSWORD", "VERIFY_EMAIL")
}
