package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/**
 * A change made through the Admin API (`AdminEventRepresentation`).
 *
 * @param time
 *   when it happened, in epoch milliseconds
 * @param operationType
 *   `CREATE`, `UPDATE`, `DELETE` or `ACTION`
 * @param resourceType
 *   the kind of resource, such as `USER`
 * @param resourcePath
 *   the path of the resource from the realm, such as `users/<id>`
 * @param representation
 *   the JSON sent with the change, when the realm keeps the details
 */
case class AdminEvent(
  id:             Option[String]            = None,
  time:           Long,
  realmId:        Option[String]            = None,
  authDetails:    Option[AuthDetails]       = None,
  operationType:  OperationType,
  resourceType:   Option[AdminResourceType] = None,
  resourcePath:   Option[String]            = None,
  representation: Option[String]            = None,
  error:          Option[String]            = None,
  details:        Map[String, String]       = Map.empty
) derives DecoderObject
