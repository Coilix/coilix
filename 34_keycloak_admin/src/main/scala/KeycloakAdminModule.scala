package dev.coilix.keycloak.admin

import dev.coilix.context.CoilixModule

/** Adds [[dev.coilix.keycloak.admin.KeycloakAdminConfiguration]]; `coilix.modules.keycloak-admin.enabled = false` turns it off. */
final class KeycloakAdminModule extends CoilixModule {

  override def name: String = "keycloak-admin"

  override def components: List[Class[?]] = List(classOf[KeycloakAdminConfiguration])
}
