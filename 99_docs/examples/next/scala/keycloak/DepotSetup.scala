package com.example
package keycloak

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.KeycloakAdminClient
import dev.coilix.keycloak.admin.KeycloakError
import dev.coilix.keycloak.admin.model.EventsConfig
import dev.coilix.keycloak.admin.model.GroupId
import dev.coilix.keycloak.admin.model.NewGroup
import dev.coilix.keycloak.admin.model.NewRole
import dev.coilix.keycloak.admin.model.RealmChange

final class DepotSetup(client: KeycloakAdminClient) {

  def create(name: String): EitherIO[KeycloakError, GroupId] = {
    val depot = client.realm(name)
    for {
      _       <- client.realms.create(name, RealmChange(displayName = Some("Depot"), accessTokenLifespan = Some(300)))
      _       <- depot.updateEventsConfig(EventsConfig(eventsEnabled = true, enabledEventTypes = List("LOGIN", "LOGIN_ERROR")))
      staff   <- depot.groups.create(NewGroup("staff"))
      pickers <- depot.groups.createChild(staff, NewGroup("pickers"))
      _       <- depot.roles.create(NewRole("picker"))
      picker  <- depot.roles.get("picker")
      _       <- depot.groups.roles(pickers).grantRealm(List(picker))
      _       <- depot.addDefaultGroup(staff)
    } yield pickers
  }
}
