package dev.coilix.keycloak.admin

import dev.coilix.config.enums.EnumResolver
import dev.coilix.keycloak.admin.model.EventType

/**
 * The filters of the user events of a realm (`GET /events`). Filters left empty are not sent.
 *
 * @param types
 *   the event types, such as `LOGIN`, each sent as `type`
 * @param dateFrom
 *   the first day, as `yyyy-MM-dd`
 * @param dateTo
 *   the last day, as `yyyy-MM-dd`
 * @param direction
 *   `asc` or `desc` by time
 */
case class EventQuery(
  types:     List[EventType] = Nil,
  client:    Option[String]  = None,
  user:      Option[String]  = None,
  ipAddress: Option[String]  = None,
  dateFrom:  Option[String]  = None,
  dateTo:    Option[String]  = None,
  direction: Option[String]  = None
) {

  /** The filters as query parameters. */
  def parameters: List[(String, Option[String])] =
    types.map(kind => "type" -> Some(EnumResolver.nameOf(kind))) ++ List(
      "client"    -> client,
      "user"      -> user,
      "ipAddress" -> ipAddress,
      "dateFrom"  -> dateFrom,
      "dateTo"    -> dateTo,
      "direction" -> direction
    )
}
