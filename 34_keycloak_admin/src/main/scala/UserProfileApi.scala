package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.UserProfileConfig
import dev.coilix.keycloak.admin.model.UserProfileMetadata

/**
 * The user profile of a realm (`/admin/realms/{realm}/users/profile`): which attributes users have, who must fill and may edit
 * them, and how they are validated.
 *
 * @param client
 *   sends the calls
 * @param realm
 *   the path of the realm
 */
case class UserProfileApi(client: KeycloakAdminClient, realm: AdminPath) {

  private val profile: AdminPath = realm / "users" / "profile"

  /** The configuration of the user profile. */
  def config: EitherIO[KeycloakError, UserProfileConfig] =
    client.send(AdminRequest.read[UserProfileConfig](AdminMethod.Get, profile))

  /** Replaces the configuration of the user profile and returns it as Keycloak stored it; `Invalid` for a configuration it refuses. */
  def update(config: UserProfileConfig): EitherIO[KeycloakError, UserProfileConfig] =
    client.send(AdminRequest.read[UserProfileConfig](AdminMethod.Put, profile).withJson(config))

  /** The attributes and groups of the user profile as the admin console shows them. */
  def metadata: EitherIO[KeycloakError, UserProfileMetadata] =
    client.send(AdminRequest.read[UserProfileMetadata](AdminMethod.Get, profile / "metadata"))
}
