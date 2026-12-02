package dev.coilix.demo
package workshop

import cats.syntax.all.*
import dev.coilix.annotation.Service
import dev.coilix.common.EitherIO
import dev.coilix.config.valuetype.Secret
import dev.coilix.keycloak.admin.AdminMethod
import dev.coilix.keycloak.admin.AdminOperation
import dev.coilix.keycloak.admin.KeycloakAdminClients
import dev.coilix.keycloak.admin.KeycloakError
import dev.coilix.keycloak.admin.RealmApi
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.DecisionEffect
import dev.coilix.keycloak.admin.model.EvaluatedResource
import dev.coilix.keycloak.admin.model.NewUser
import dev.coilix.keycloak.admin.model.PolicyEvaluation
import dev.coilix.keycloak.admin.model.RequiredActionAlias
import dev.coilix.keycloak.admin.model.UserId
import dev.coilix.keycloak.admin.model.Workflow
import dev.coilix.keycloak.admin.model.WorkflowId
import dev.coilix.keycloak.admin.model.WorkflowStep

/**
 * Opens the Keycloak accounts of new staff in the realm `northside` through the Admin API client `northside`: creates the user,
 * grants the realm role of the workshop and e-mails the link that sets the password and verifies the e-mail; lists the team of a role from
 * its group; rotates the secret of the board client; requires a one-time password from new staff, unlocks
 * locked accounts, ends the sessions of an account, disables dormant accounts through a workflow, translates the sign-in page and asks the authorization services of the board what staff may do with job cards.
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

  /** Ends every session of the account `username`, for example when a phone with the board is lost; how many it ended. */
  def signOut(username: String): EitherIO[KeycloakError, Int] =
    northside.users.find(username).flatMap {
      case Some(user) =>
        northside.users.sessions(user.id).flatMap(_.traverse(session => northside.deleteSession(session.id))).map(_.size)
      case None       => EitherIO.right(0)
    }

  /**
   * Makes Keycloak warn every new account that stays unused for 30 days and disable it 30 days later, through a workflow of the
   * realm; returns its id.
   */
  def disableDormantAccounts: EitherIO[KeycloakError, WorkflowId] =
    northside.workflows.create(Workflow(
      "disable-dormant-staff",
      on    = Some("user_created"),
      steps = List(
        WorkflowStep(
          "notify-user",
          after                            = Some("30d"),
          settings                         = Map("message" -> "Sign in to the workshop board to keep your account")
        ),
        WorkflowStep("disable-user", after = Some("30d"))
      )
    ))

  /** Sets the texts of the sign-in page in `locale`, such as its title, over those of the theme. */
  def translateSignIn(locale: String, texts: Map[String, String]): EitherIO[KeycloakError, Unit] =
    northside.localization.addTexts(locale, texts)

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

  /**
   * Whether the permissions of the board client let `username` use `scope` of the resource `job-card`, such as `close`;
   * false for an unknown user.
   */
  def mayUseJobCards(username: String, scope: String): EitherIO[KeycloakError, Boolean] =
    for {
      user    <- northside.users.find(username)
      board   <- boardId
      allowed <- user.fold(EitherIO.right[KeycloakError, Boolean](false))(found => evaluated(board, found.id, scope))
    } yield allowed

  private def boardId: EitherIO[KeycloakError, ClientUuid] =
    northside.clients.find(StaffAccounts.Board).flatMap(board =>
      EitherIO.fromOption(board.map(_.id), KeycloakError.Rejected(StaffAccounts.FindBoard, "no client workshop-board"))
    )

  private def evaluated(board: ClientUuid, user: UserId, scope: String): EitherIO[KeycloakError, Boolean] = {
    val authorization = northside.clients.authorization(board)
    authorization.resources.find(StaffAccounts.JobCards).flatMap {
      case Some(cards) => decision(authorization.policies.evaluate(evaluation(user, cards.id.toList, scope)).map(_.status))
      case None        => EitherIO.right(false)
    }
  }

  private def evaluation(user: UserId, cards: List[String], scope: String): PolicyEvaluation =
    PolicyEvaluation(userId = Some(user.value), resources = cards.map(EvaluatedResource(_, List(scope))))

  private def decision(status: EitherIO[KeycloakError, DecisionEffect]): EitherIO[KeycloakError, Boolean] =
    status.map(_ == DecisionEffect.Permit)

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
  val FirstSignIn: List[RequiredActionAlias] = List(RequiredActionAlias.UpdatePassword, RequiredActionAlias.VerifyEmail)

  /** The required action that sets up a one-time password. */
  val ConfigureOtp: RequiredActionAlias = RequiredActionAlias.ConfigureTotp

  /** The client of the workshop board. */
  val Board: String = "workshop-board"

  /** The resource of the board that stands for the job cards. */
  val JobCards: String = "job-card"

  /** The search for the board client, named in the error when it is missing. */
  val FindBoard: AdminOperation = AdminOperation(AdminMethod.Get, "/admin/realms/{realm}/clients")
}
