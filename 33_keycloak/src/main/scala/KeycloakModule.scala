package dev.coilix.keycloak

import dev.coilix.annotation.Registered
import dev.coilix.context.CoilixModule

/** Adds [[dev.coilix.keycloak.KeycloakConfiguration]]; `coilix.modules.keycloak.enabled = false` turns it off. */
@Registered
object KeycloakModule extends CoilixModule {

  override def components: List[Class[?]] = List(classOf[KeycloakConfiguration])
}
