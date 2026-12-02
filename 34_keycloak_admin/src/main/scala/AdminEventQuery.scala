package dev.coilix.keycloak.admin

/**
 * The filters of the admin events of a realm (`GET /admin-events`). Filters left empty are not sent.
 *
 * @param operationTypes
 *   `CREATE`, `UPDATE`, `DELETE` or `ACTION`, each sent as `operationTypes`
 * @param resourceTypes
 *   the kinds of resources, such as `USER`, each sent as `resourceTypes`
 * @param resourcePath
 *   the path of the resource from the realm, `*` matching any segment
 * @param authRealm
 *   the realm of who made the change
 * @param dateFrom
 *   the first day, as `yyyy-MM-dd`
 * @param dateTo
 *   the last day, as `yyyy-MM-dd`
 * @param direction
 *   `asc` or `desc` by time
 */
case class AdminEventQuery(
  operationTypes: List[String]   = Nil,
  resourceTypes:  List[String]   = Nil,
  resourcePath:   Option[String] = None,
  authRealm:      Option[String] = None,
  authClient:     Option[String] = None,
  authUser:       Option[String] = None,
  authIpAddress:  Option[String] = None,
  dateFrom:       Option[String] = None,
  dateTo:         Option[String] = None,
  direction:      Option[String] = None
) {

  /** The filters as query parameters. */
  def parameters: List[(String, Option[String])] =
    operationTypes.map(kind => "operationTypes" -> Some(kind)) ++ resourceTypes.map(kind => "resourceTypes" -> Some(kind)) ++ List(
      "resourcePath"  -> resourcePath,
      "authRealm"     -> authRealm,
      "authClient"    -> authClient,
      "authUser"      -> authUser,
      "authIpAddress" -> authIpAddress,
      "dateFrom"      -> dateFrom,
      "dateTo"        -> dateTo,
      "direction"     -> direction
    )
}
