package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/** The owner of an authorization resource: the client of the resource server or a user (`ResourceOwnerRepresentation`). */
case class ResourceOwner(id: Option[String] = None, name: Option[String] = None) derives JsonObject
