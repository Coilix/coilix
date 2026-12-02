package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.Realm
import dev.coilix.keycloak.admin.model.RealmChange

/**
 * The realms the signed-in client may see (`/admin/realms`). The settings and services of one realm are in
 * [[dev.coilix.keycloak.admin.RealmApi]].
 *
 * @param client
 *   sends the calls
 */
case class RealmsApi(client: KeycloakAdminClient) {

  /** The realms, with only their names and display names when `brief`. */
  def list(brief: Boolean = true): EitherIO[KeycloakError, List[Realm]] =
    client.send(AdminRequest.read[List[Realm]](AdminMethod.Get, AdminPath.realms).brief(brief))

  /** Creates the realm `name` with `settings`, enabled unless they say otherwise; `Conflict` when the name is taken. */
  def create(name: String, settings: RealmChange = RealmChange()): EitherIO[KeycloakError, Unit] =
    client.send(
      AdminRequest.run(
        AdminMethod.Post,
        AdminPath.realms
      ).withJson(settings.copy(realm = Some(name), enabled = settings.enabled.orElse(Some(true))))
    )
}
