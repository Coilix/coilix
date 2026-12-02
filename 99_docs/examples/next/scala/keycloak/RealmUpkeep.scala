package com.example
package keycloak

import cats.syntax.all.*
import dev.coilix.common.EitherIO
import dev.coilix.config.valuetype.Secret
import dev.coilix.keycloak.admin.KeycloakAdminClient
import dev.coilix.keycloak.admin.KeycloakError
import dev.coilix.keycloak.admin.RealmApi
import dev.coilix.keycloak.admin.model.ClientPolicies
import dev.coilix.keycloak.admin.model.ClientPolicy
import dev.coilix.keycloak.admin.model.ClientPolicyCondition
import dev.coilix.keycloak.admin.model.ClientPolicyExecutor
import dev.coilix.keycloak.admin.model.ClientProfile
import dev.coilix.keycloak.admin.model.ClientProfiles
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.ImportPolicy
import dev.coilix.keycloak.admin.model.KeyStoreFormat
import dev.coilix.keycloak.admin.model.KeyStoreSettings
import dev.coilix.keycloak.admin.model.PartialImportResult
import dev.coilix.keycloak.admin.model.UserId
import io.circe.Json
import scodec.bits.ByteVector

final class RealmUpkeep(client: KeycloakAdminClient) {
  private def realm: RealmApi = client.realm("staff")

  def translateSignIn: EitherIO[KeycloakError, Unit] =
    realm.localization.addTexts("pl", Map("loginTitle" -> "Panel pracownika", "doLogIn" -> "Zaloguj"))

  def requirePkce: EitherIO[KeycloakError, Unit] = {
    val strict =
      ClientProfile("strict", executors = List(ClientPolicyExecutor("pkce-enforcer", Map("auto-configure" -> Json.True))))
    val public = ClientPolicyCondition("client-access-type", Map("type" -> Json.arr(Json.fromString("public"))))
    for {
      _ <- realm.clientPolicies.updateProfiles(ClientProfiles(List(strict)))
      _ <- realm.clientPolicies.updatePolicies(ClientPolicies(List(ClientPolicy(
             "public-pkce",
             conditions = List(public),
             profiles   = List("strict")
           ))))
    } yield ()
  }

  def copyGroupsFrom(other: RealmApi): EitherIO[KeycloakError, PartialImportResult] =
    other.partialExport(groupsAndRoles = true).flatMap { exported =>
      realm.partialImport(Json.obj("groups" -> exported.hcursor.downField("groups").focus.getOrElse(Json.arr())), ImportPolicy.Skip)
    }

  def keyStoreOf(id: ClientUuid, password: Secret): EitherIO[KeycloakError, ByteVector] =
    realm.clients.downloadKeyStore(id, "jwt.credential", KeyStoreSettings(KeyStoreFormat.Pkcs12, "signing", password, password))

  def offboard(user: UserId): EitherIO[KeycloakError, Unit] =
    for {
      consents <- realm.users.consents(user)
      _        <- consents.traverse(consent => realm.users.revokeConsent(user, consent.clientId))
      sessions <- realm.users.sessions(user)
      _        <- sessions.traverse(session => realm.deleteSession(session.id))
    } yield ()
}
