package dev.coilix.keycloak.admin

import dev.coilix.annotation.Registered
import dev.coilix.context.CoilixModule

/** Adds [[dev.coilix.keycloak.admin.KeycloakAdminConfiguration]]; `coilix.modules.keycloak-admin.enabled = false` turns it off. */
@Registered
object KeycloakAdminModule extends CoilixModule {

  override def components: List[Class[?]] = List(classOf[KeycloakAdminConfiguration])
}
