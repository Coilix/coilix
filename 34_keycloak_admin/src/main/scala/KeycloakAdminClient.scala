package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.ServerInfo

/**
 * A client of the Admin REST API of one Keycloak, signed in as one client. [[realm]] gives the services of any realm the
 * signed-in client may manage:
 *
 * ```scala
 * val shop = clients.client("main").realm("shop")
 * shop.users.create(NewUser("ann", email = Some("ann@example.com"))).flatMap(shop.users.get(_))
 * ```
 */
trait KeycloakAdminClient {

  /** The name of the client in `coilix.keycloak.admin.clients`. */
  def name: String

  /** Sends `request` with a valid access token and reads its answer; a `401` is sent once more with a new token. */
  def send[A](request: AdminRequest[A]): EitherIO[KeycloakError, A]

  /** What the Keycloak server runs and offers: its version, themes, providers and password policy rules. */
  def serverInfo: EitherIO[KeycloakError, ServerInfo] = send(AdminRequest.read[ServerInfo](AdminMethod.Get, AdminPath.serverInfo))

  /** The realms the signed-in client may see. */
  def realms: RealmsApi = RealmsApi(this)

  /** The services of the realm `realm`. */
  def realm(realm: String): RealmApi = RealmApi(this, realm)
}
