package dev.coilix.demo
package workshop

import dev.coilix.annotation.Service
import dev.coilix.common.EitherIO
import dev.coilix.config.valuetype.Secret
import dev.coilix.keycloak.admin.AdminMethod
import dev.coilix.keycloak.admin.AdminOperation
import dev.coilix.keycloak.admin.KeycloakAdminClients
import dev.coilix.keycloak.admin.KeycloakError
import dev.coilix.keycloak.admin.RealmApi
import dev.coilix.keycloak.admin.model.NewUser
import dev.coilix.keycloak.admin.model.UserId

/**
 * Opens the Keycloak accounts of new staff in the realm `northside` through the Admin API client `northside`: creates the user,
 * grants the realm role of the workshop and e-mails the link that sets the password and verifies the e-mail; lists the team of a role from
 * its group; rotates the secret of the board client; requires a one-time password from new staff and unlocks
 * locked accounts.
 *
 * @param clients
 *   the Admin API clients of the application
 */
@Service
case class StaffAccounts(clients: KeycloakAdminClients) {

  private def northside: RealmApi = clients.client("northside").realm("northside")

  /** Opens the account `username` with `email` and grants it `role`; `Conflict` when the name or e-mail is taken. */
  def hire(username: String, email: String, role: WorkshopRole): EitherIO[KeycloakError, UserId] =
    for {
      id      <- northside.users.create(NewUser(username, email = Some(email), requiredActions = StaffAccounts.FirstSignIn))
      granted <- northside.roles.get(role.name)
      _       <- northside.users.roles(id).grantRealm(List(granted))
      _       <- northside.users.executeActionsEmail(id, StaffAccounts.FirstSignIn, clientId = Some("workshop-board"))
    } yield id

  /** Lifts the lockout that brute force detection put on the account `username`; whether there was such an account. */
  def unlock(username: String): EitherIO[KeycloakError, Boolean] =
    northside.users.find(username).flatMap {
      case Some(user) => northside.attackDetection.clear(user.id).map(_ => true)
      case None       => EitherIO.right(false)
    }

  /** Makes every new account of the realm set up a one-time password at its first sign-in. */
  def requireOtp: EitherIO[KeycloakError, Unit] =
    northside.requiredActions.get(StaffAccounts.ConfigureOtp).flatMap { otp =>
      northside.requiredActions.update(StaffAccounts.ConfigureOtp, otp.copy(enabled = true, defaultAction = true))
    }

  /** Gives the client `workshop-board` a new secret, for example after a board is lost, and returns it. */
  def rotateBoardSecret: EitherIO[KeycloakError, Secret] =
    for {
      board  <- northside.clients.find(StaffAccounts.Board)
      id     <- EitherIO.fromOption(board.map(_.id), KeycloakError.Rejected(StaffAccounts.FindBoard, "no client workshop-board"))
      secret <- northside.clients.regenerateSecret(id)
    } yield secret.value

  /** The user names of the staff in the group `/staff/<role>` of the realm, such as `/staff/mechanic`. */
  def team(role: WorkshopRole): EitherIO[KeycloakError, List[String]] =
    for {
      group   <- northside.groups.byPath(s"/staff/${role.name}")
      members <- northside.groups.members(group.id)
    } yield members.map(_.username).sorted
}

/** The actions of the first sign-in of new staff. */
object StaffAccounts {

  /** Set a password and verify the e-mail. */
  val FirstSignIn: List[String] = List("UPDATE_PASSWORD", "VERIFY_EMAIL")

  /** The required action that sets up a one-time password. */
  val ConfigureOtp: String = "CONFIGURE_TOTP"

  /** The client of the workshop board. */
  val Board: String = "workshop-board"

  /** The search for the board client, named in the error when it is missing. */
  val FindBoard: AdminOperation = AdminOperation(AdminMethod.Get, "/admin/realms/{realm}/clients")
}
