package com.example
package keycloak

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.keycloak.admin.AdminMethod
import dev.coilix.keycloak.admin.AdminPath
import dev.coilix.keycloak.admin.AdminRequest
import dev.coilix.keycloak.admin.KeycloakAdminClient
import dev.coilix.keycloak.admin.KeycloakError

final class GroupCount(client: KeycloakAdminClient) {

  def of(realm: String, search: Option[String]): EitherT[IO, KeycloakError, Long] =
    client
      .send(AdminRequest.read[Map[String, Long]](AdminMethod.Get, AdminPath.realm(realm) / "groups" / "count").search(search))
      .map(_.getOrElse("count", 0L))
}
