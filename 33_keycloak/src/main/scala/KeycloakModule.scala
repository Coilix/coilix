package dev.coilix.keycloak

import dev.coilix.context.CoilixModule

/** Adds [[dev.coilix.keycloak.KeycloakConfiguration]]; `coilix.modules.keycloak.enabled = false` turns it off. */
final class KeycloakModule extends CoilixModule {

  override def name: String = "keycloak"

  override def components: List[Class[?]] = List(classOf[KeycloakConfiguration])
}
