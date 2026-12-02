package dev.coilix.keycloak.admin

import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.Credential
import dev.coilix.keycloak.admin.model.CredentialType
import dev.coilix.keycloak.admin.model.FederatedIdentity
import dev.coilix.keycloak.admin.model.Group
import dev.coilix.keycloak.admin.model.GroupId
import dev.coilix.keycloak.admin.model.Impersonation
import dev.coilix.keycloak.admin.model.ManagementPermissions
import dev.coilix.keycloak.admin.model.NewUser
import dev.coilix.keycloak.admin.model.PasswordCredential
import dev.coilix.keycloak.admin.model.RequiredActionAlias
import dev.coilix.keycloak.admin.model.User
import dev.coilix.keycloak.admin.model.UserChange
import dev.coilix.keycloak.admin.model.UserConsent
import dev.coilix.keycloak.admin.model.UserId
import dev.coilix.keycloak.admin.model.UserSession
import fs2.Chunk
import fs2.Stream
import scala.concurrent.duration.FiniteDuration

/**
 * The users of a realm (`/admin/realms/{realm}/users`).
 *
 * @param client
 *   sends the calls
 * @param realm
 *   the path of the realm
 */
case class UsersApi(client: KeycloakAdminClient, realm: AdminPath) {

  private val users: AdminPath = realm / "users"

  /** The users that match `query`, one page. */
  def list(query: UserQuery = UserQuery(), page: Page = Page()): EitherIO[KeycloakError, List[User]] =
    client.send(AdminRequest.read[List[User]](AdminMethod.Get, users).withQuery(query.parameters*).paged(page))

  /** All users that match `query`, read in pages of `pageSize`; an error fails the stream with its exception. */
  def stream(query: UserQuery = UserQuery(), pageSize: Int = 100): Stream[IO, User] =
    Stream.unfoldChunkEval[IO, Option[Int], User](Some(0)) {
      case Some(first) => pageOf(query, first, pageSize).map(found =>
          Some(Chunk.from(found) -> Option.when(found.size == pageSize)(first + pageSize))
        )
      case None        => IO.pure(None)
    }

  /** How many users match the filters of `query`. */
  def count(query: UserQuery = UserQuery()): EitherIO[KeycloakError, Int] =
    client.send(AdminRequest.read[Int](AdminMethod.Get, users / "count").withQuery(query.filters*))

  /** The user with exactly the user name `username`, if there is one. */
  def find(username: String): EitherIO[KeycloakError, Option[User]] =
    list(UserQuery.byUsername(username)).map(_.find(_.username.equalsIgnoreCase(username)))

  /** Creates `user` and returns its id; `Conflict` when the user name or e-mail is taken. */
  def create(user: NewUser): EitherIO[KeycloakError, UserId] =
    client.send(AdminRequest.create(users, UserId(_)).withJson(user))

  /** The user `id`, with the description of its user profile when `profileMetadata`. */
  def get(id: UserId, profileMetadata: Boolean = false): EitherIO[KeycloakError, User] =
    client.send(AdminRequest.read[User](AdminMethod.Get, user(id)).withQuery("userProfileMetadata" ->
      Option.when(profileMetadata)("true")))

  /** Changes the user `id`. */
  def update(id: UserId, change: UserChange): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, user(id)).withJson(change))

  /** Deletes the user `id`. */
  def delete(id: UserId): EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, user(id)))

  /** Sets the password of the user `id`; `Invalid` when the password policy refuses it. */
  def resetPassword(id: UserId, password: PasswordCredential): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, user(id) / "reset-password").withJson(password))

  /**
   * E-mails the user `id` a link to take the required actions `actions`, such as `UpdatePassword`, valid for `lifespan`, that
   * returns to `redirectUri` of the client `clientId`.
   */
  def executeActionsEmail(
    id:          UserId,
    actions:     List[RequiredActionAlias],
    clientId:    Option[String]         = None,
    redirectUri: Option[String]         = None,
    lifespan:    Option[FiniteDuration] = None
  ): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(
      AdminMethod.Put,
      user(id) / "execute-actions-email"
    ).withJson(actions).withQuery(linkOf(clientId, redirectUri, lifespan)*))

  /**
   * E-mails the user `id` a link to set a new password that returns to `redirectUri` of the client `clientId`; the older form of
   * [[dev.coilix.keycloak.admin.UsersApi.executeActionsEmail]] with `UpdatePassword`.
   */
  def resetPasswordEmail(id: UserId, clientId: Option[String] = None, redirectUri: Option[String] = None)
    : EitherIO[KeycloakError, Unit] =
    client.send(
      AdminRequest
        .run(AdminMethod.Put, user(id) / "reset-password-email")
        .withQuery("client_id" -> clientId, "redirect_uri" -> redirectUri)
    )

  /** E-mails the user `id` a link that verifies its e-mail address. */
  def sendVerifyEmail(
    id:          UserId,
    clientId:    Option[String]         = None,
    redirectUri: Option[String]         = None,
    lifespan:    Option[FiniteDuration] = None
  ): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(
      AdminMethod.Put,
      user(id) / "send-verify-email"
    ).withQuery(linkOf(clientId, redirectUri, lifespan)*))

  /** Ends all sessions of the user `id`. */
  def logout(id: UserId): EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Post, user(id) / "logout"))

  /** The sessions of the user `id`. */
  def sessions(id: UserId): EitherIO[KeycloakError, List[UserSession]] =
    client.send(AdminRequest.read[List[UserSession]](AdminMethod.Get, user(id) / "sessions"))

  /** The stored credentials of the user `id`, without their secrets. */
  def credentials(id: UserId): EitherIO[KeycloakError, List[Credential]] =
    client.send(AdminRequest.read[List[Credential]](AdminMethod.Get, user(id) / "credentials"))

  /** Deletes the credential `credentialId` of the user `id`. */
  def deleteCredential(id: UserId, credentialId: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, user(id) / "credentials" / ("credentialId" -> credentialId)))

  /** Sets the label of the credential `credentialId` of the user `id`, such as the name of a security key. */
  def labelCredential(id: UserId, credentialId: String, label: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(
      AdminMethod.Put,
      user(id) / "credentials" / ("credentialId" -> credentialId) / "userLabel"
    ).withText(label))

  /** Puts the credential `credentialId` of the user `id` first, which Keycloak offers first at sign-in. */
  def moveCredentialToFirst(id: UserId, credentialId: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, user(id) / "credentials" / ("credentialId" -> credentialId) / "moveToFirst"))

  /** Puts the credential `credentialId` of the user `id` right after the credential `previousId`. */
  def moveCredentialAfter(id: UserId, credentialId: String, previousId: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(
      AdminMethod.Post,
      user(id) / "credentials" / ("credentialId" -> credentialId) / "moveAfter" / ("newPreviousCredentialId" -> previousId)
    ))

  /** Disables the credentials of the types `types`, such as `password`, that a user federation keeps for the user `id`. */
  def disableCredentialTypes(id: UserId, types: List[CredentialType]): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, user(id) / "disable-credential-types").withJson(types))

  /** The types of credentials a user federation keeps for the user `id`. */
  def storageCredentialTypes(id: UserId): EitherIO[KeycloakError, List[CredentialType]] =
    client.send(AdminRequest.read[List[CredentialType]](AdminMethod.Get, user(id) / "configured-user-storage-credential-types"))

  /** The clients the user `id` gave consent to, with the scopes it granted. */
  def consents(id: UserId): EitherIO[KeycloakError, List[UserConsent]] =
    client.send(AdminRequest.read[List[UserConsent]](AdminMethod.Get, user(id) / "consents"))

  /** Revokes the consent of the user `id` to the client `clientId` and its offline tokens. */
  def revokeConsent(id: UserId, clientId: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, user(id) / "consents" / ("client" -> clientId)))

  /** The offline sessions of the user `id` at the client `clientUuid`. */
  def offlineSessions(id: UserId, clientUuid: ClientUuid): EitherIO[KeycloakError, List[UserSession]] =
    client.send(AdminRequest.read[List[UserSession]](
      AdminMethod.Get,
      user(id) / "offline-sessions" / ("clientUuid" -> clientUuid.value)
    ))

  /** Makes the browser session of the signed-in admin act as the user `id`; needs the impersonation feature and role. */
  def impersonate(id: UserId): EitherIO[KeycloakError, Impersonation] =
    client.send(AdminRequest.read[Impersonation](AdminMethod.Post, user(id) / "impersonation"))

  /** The attributes of the user `id` that its user profile does not define, when the realm keeps them. */
  def unmanagedAttributes(id: UserId): EitherIO[KeycloakError, Map[String, List[String]]] =
    client.send(AdminRequest.read[Map[String, List[String]]](AdminMethod.Get, user(id) / "unmanagedAttributes"))

  /** The number of groups of the user `id`, of those whose name contains `search` when given. */
  def groupCount(id: UserId, search: Option[String] = None): EitherIO[KeycloakError, Long] =
    client.send(AdminRequest.read[Map[String, Long]](AdminMethod.Get, user(id) / "groups" / "count").search(search)).map(
      _.getOrElse("count", 0L)
    )

  /** The accounts at identity providers linked to the user `id`. */
  def federatedIdentities(id: UserId): EitherIO[KeycloakError, List[FederatedIdentity]] =
    client.send(AdminRequest.read[List[FederatedIdentity]](AdminMethod.Get, user(id) / "federated-identity"))

  /** Links the user `id` to `identity`; `Conflict` when the account is linked already. */
  def linkIdentity(id: UserId, identity: FederatedIdentity): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, identityPath(id, identity.identityProvider)).withJson(identity))

  /** Removes the link of the user `id` to the identity provider `provider`. */
  def unlinkIdentity(id: UserId, provider: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, identityPath(id, provider)))

  /** The groups of the user `id` whose name contains `search`, one page. */
  def groups(
    id:     UserId,
    search: Option[String] = None,
    page:   Page           = Page(),
    brief:  Boolean        = true
  ): EitherIO[KeycloakError, List[Group]] =
    client.send(
      AdminRequest
        .read[List[Group]](AdminMethod.Get, user(id) / "groups")
        .search(search).brief(brief).paged(page)
    )

  /** Adds the user `id` to the group `group`. */
  def joinGroup(id: UserId, group: GroupId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, user(id) / "groups" / ("groupId" -> group.value)))

  /** Removes the user `id` from the group `group`. */
  def leaveGroup(id: UserId, group: GroupId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, user(id) / "groups" / ("groupId" -> group.value)))

  /** The roles granted to the user `id`. */
  def roles(id: UserId): RoleMappingsApi = RoleMappingsApi.roles(client, user(id))

  /** Whether fine-grained admin permissions manage the users of the realm. */
  def managementPermissions: EitherIO[KeycloakError, ManagementPermissions] =
    client.send(AdminRequest.read[ManagementPermissions](AdminMethod.Get, realm / "users-management-permissions"))

  /** Turns fine-grained admin permissions of the users of the realm on or off and returns them. */
  def manage(enabled: Boolean): EitherIO[KeycloakError, ManagementPermissions] =
    client.send(
      AdminRequest.read[ManagementPermissions](
        AdminMethod.Put,
        realm / "users-management-permissions"
      ).withJson(ManagementPermissions(enabled))
    )

  private def user(id: UserId): AdminPath = users / ("user-id" -> id.value)

  private def identityPath(id: UserId, provider: String): AdminPath = user(id) / "federated-identity" / ("provider" -> provider)

  private def pageOf(query: UserQuery, first: Int, size: Int): IO[List[User]] =
    list(query, Page.of(first, size)).value.flatMap(found => IO.fromEither(found.left.map(_.exception)))

  private def linkOf(
    clientId:    Option[String],
    redirectUri: Option[String],
    lifespan:    Option[FiniteDuration]
  ): List[(String, Option[String])] =
    List("client_id" -> clientId, "redirect_uri" -> redirectUri, "lifespan" -> lifespan.map(_.toSeconds.toString))
}
