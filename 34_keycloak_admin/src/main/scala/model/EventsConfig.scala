package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * What events a realm records (`RealmEventsConfigRepresentation`).
 *
 * @param eventsExpiration
 *   how long user events are kept, in seconds
 * @param eventsListeners
 *   the event listeners, such as `jboss-logging`
 * @param enabledEventTypes
 *   the user event types recorded
 * @param adminEventsDetailsEnabled
 *   whether admin events keep the JSON of the change
 */
case class EventsConfig(
  eventsEnabled:             Boolean      = false,
  eventsExpiration:          Option[Long] = None,
  eventsListeners:           List[String] = Nil,
  enabledEventTypes:         List[String] = Nil,
  adminEventsEnabled:        Boolean      = false,
  adminEventsDetailsEnabled: Boolean      = false
) derives JsonObject
