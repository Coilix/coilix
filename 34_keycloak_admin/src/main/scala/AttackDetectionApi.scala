package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.BruteForceStatus
import dev.coilix.keycloak.admin.model.UserId

/**
 * Brute force detection of a realm (`/admin/realms/{realm}/attack-detection/brute-force/users`).
 *
 * @param client
 *   sends the calls
 * @param realm
 *   the path of the realm
 */
case class AttackDetectionApi(client: KeycloakAdminClient, realm: AdminPath) {

  private val users: AdminPath = realm / "attack-detection" / "brute-force" / "users"

  /** Whether the user `id` is locked out, with the failed sign-ins counted. */
  def status(id: UserId): EitherIO[KeycloakError, BruteForceStatus] =
    client.send(AdminRequest.read[BruteForceStatus](AdminMethod.Get, users / ("userId" -> id.value)))

  /** Lifts the lockout of the user `id` and forgets its failed sign-ins. */
  def clear(id: UserId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, users / ("userId" -> id.value)))

  /** Lifts the lockouts of all users of the realm. */
  def clearAll: EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, users))
}
