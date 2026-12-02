package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * A resource a resource server protects, such as the invoices of an API (`ResourceRepresentation`). A new resource has no id;
 * replacing a resource keeps the attributes Keycloak has when `attributes` is empty.
 *
 * @param type
 *   the type that resource-based permissions can cover all resources of, such as `urn:orders:invoice`
 * @param uris
 *   the paths of the resource, such as `/invoices/{id}`
 * @param scopes
 *   the scopes the resource has; a new one needs only their names
 * @param owner
 *   the client of the resource server or a user; Keycloak sets it when not given
 * @param ownerManagedAccess
 *   whether its owner manages who may use it
 */
case class AuthorizationResource(
  id:                 Option[String]            = None,
  name:               String,
  displayName:        Option[String]            = None,
  `type`:             Option[String]            = None,
  uris:               List[String]              = Nil,
  scopes:             List[AuthorizationScope]  = Nil,
  iconUri:            Option[String]            = None,
  owner:              Option[ResourceOwner]     = None,
  ownerManagedAccess: Boolean                   = false,
  attributes:         Map[String, List[String]] = Map.empty
)

/** Reads and writes [[dev.coilix.keycloak.admin.model.AuthorizationResource]] with the field names of Keycloak. */
object AuthorizationResource {

  /** `id` as `_id` and `iconUri` as `icon_uri`. */
  given JsonObject[AuthorizationResource] =
    RenamedFields(JsonObject.derived[AuthorizationResource], "id" -> "_id", "iconUri" -> "icon_uri")
}
