package com.example
package keycloak

import dev.coilix.common.EitherIO
import dev.coilix.config.valuetype.Secret
import dev.coilix.keycloak.admin.KeycloakAdminClient
import dev.coilix.keycloak.admin.KeycloakError
import dev.coilix.keycloak.admin.model.Component
import dev.coilix.keycloak.admin.model.LdapConnectionTest
import dev.coilix.keycloak.admin.model.LdapTestAction
import dev.coilix.keycloak.admin.model.ProfileAttribute
import dev.coilix.keycloak.admin.model.ProfilePermissions
import dev.coilix.keycloak.admin.model.SynchronizationResult

final class DirectoryFederation(client: KeycloakAdminClient) {
  private val staff = client.realm("staff")

  private val url = "ldaps://ldap.example.com"

  private val plant =
    ProfileAttribute("plant", permissions = Some(ProfilePermissions(view = List("admin", "user"), edit = List("admin"))))

  def connect(bindDn: String, password: Secret): EitherIO[KeycloakError, SynchronizationResult] =
    for {
      _       <- staff.userStorage.testLdap(LdapConnectionTest(LdapTestAction.Authentication, url, Some(bindDn), Some(password)))
      profile <- staff.userProfile.config
      _       <- staff.userProfile.update(profile.copy(attributes = profile.attributes :+ plant))
      id      <- staff.components.create(federation(bindDn, password))
      result  <- staff.userStorage.sync(id)
    } yield result

  private def federation(bindDn: String, password: Secret): Component =
    Component(
      name         = "corporate directory",
      providerId   = "ldap",
      providerType = "org.keycloak.storage.UserStorageProvider",
      config       = Map(
        "connectionUrl"  -> List(url),
        "bindDn"         -> List(bindDn),
        "bindCredential" -> List(password.value),
        "usersDn"        -> List("ou=people,dc=example,dc=com"),
        "vendor"         -> List("rhds"),
        "editMode"       -> List("READ_ONLY"),
        "fullSyncPeriod" -> List("86400")
      )
    )
}
