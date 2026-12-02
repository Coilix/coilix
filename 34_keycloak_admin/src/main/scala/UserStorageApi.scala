package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.LdapConnectionTest
import dev.coilix.keycloak.admin.model.SynchronizationResult
import io.circe.Json

/**
 * The user federations of a realm, such as LDAP, by the id of their component (`/admin/realms/{realm}/user-storage`), and the
 * tests of an LDAP server. A federation itself is created and changed as a component of kind
 * `org.keycloak.storage.UserStorageProvider`.
 *
 * @param client
 *   sends the calls
 * @param realm
 *   the path of the realm
 */
case class UserStorageApi(client: KeycloakAdminClient, realm: AdminPath) {

  private val storage: AdminPath = realm / "user-storage"

  /** Imports all users of the federation `id`, or only those changed since the last synchronization when not `full`. */
  def sync(id: String, full: Boolean = true): EitherIO[KeycloakError, SynchronizationResult] =
    client.send(
      AdminRequest
        .read[SynchronizationResult](AdminMethod.Post, provider(id) / "sync")
        .withQuery("action" -> Some(if (full) "triggerFullSync" else "triggerChangedUsersSync"))
    )

  /** Runs the mapper `mapperId` of the federation `id` towards Keycloak, or towards the federation when not `toKeycloak`. */
  def syncMapper(id: String, mapperId: String, toKeycloak: Boolean = true): EitherIO[KeycloakError, SynchronizationResult] =
    client.send(
      AdminRequest
        .read[SynchronizationResult](AdminMethod.Post, provider(id) / "mappers" / ("id" -> mapperId) / "sync")
        .withQuery("direction" -> Some(if (toKeycloak) "fedToKeycloak" else "keycloakToFed"))
    )

  /** Deletes the users imported from the federation `id`. */
  def removeImportedUsers(id: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, provider(id) / "remove-imported-users"))

  /** Turns the users imported from the federation `id` into local users. */
  def unlinkUsers(id: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, provider(id) / "unlink-users"))

  /** The name of the federation `id`. */
  def name(id: String): EitherIO[KeycloakError, String] =
    client.send(AdminRequest.read[Json](AdminMethod.Get, provider(id) / "name")).map(_.hcursor.get[String]("name").getOrElse(id))

  /** Tests the connection to an LDAP server, or signing in to it; `Invalid` with the reason of Keycloak when it fails. */
  def testLdap(test: LdapConnectionTest): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, realm / "testLDAPConnection").withJson(test))

  /** The controls and extensions an LDAP server supports, by their OIDs. */
  def ldapCapabilities(test: LdapConnectionTest): EitherIO[KeycloakError, List[Json]] =
    client.send(AdminRequest.read[List[Json]](AdminMethod.Post, realm / "ldap-server-capabilities").withJson(test))

  private def provider(id: String): AdminPath = storage / ("id" -> id)
}
