package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.ClientPolicies
import dev.coilix.keycloak.admin.model.ClientProfiles

/**
 * The client policies and client profiles of a realm (`/admin/realms/{realm}/client-policies`), which check and change the
 * clients that are registered or updated, such as requiring PKCE from public clients.
 *
 * @param client
 *   sends the calls
 * @param realm
 *   the path of the realm
 */
case class ClientPoliciesApi(client: KeycloakAdminClient, realm: AdminPath) {

  private val base: AdminPath = realm / "client-policies"

  /** The policies of the realm, and those of the server too with `includeGlobal`. */
  def policies(includeGlobal: Boolean = false): EitherIO[KeycloakError, ClientPolicies] =
    client.send(
      AdminRequest
        .read[ClientPolicies](AdminMethod.Get, base / "policies")
        .withQuery("include-global-policies" -> Option.when(includeGlobal)("true"))
    )

  /** Replaces the policies of the realm with those of `changed`; `Invalid` when one names a missing profile. */
  def updatePolicies(changed: ClientPolicies): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, base / "policies").withJson(changed.copy(globalPolicies = Nil)))

  /** The profiles of the realm, and those of the server too with `includeGlobal`. */
  def profiles(includeGlobal: Boolean = false): EitherIO[KeycloakError, ClientProfiles] =
    client.send(
      AdminRequest
        .read[ClientProfiles](AdminMethod.Get, base / "profiles")
        .withQuery("include-global-profiles" -> Option.when(includeGlobal)("true"))
    )

  /** Replaces the profiles of the realm with those of `changed`. */
  def updateProfiles(changed: ClientProfiles): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, base / "profiles").withJson(changed.copy(globalProfiles = Nil)))
}
