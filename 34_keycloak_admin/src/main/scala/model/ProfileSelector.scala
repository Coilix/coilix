package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/** The client scopes that bring an attribute of the user profile into a form (`UPAttributeSelector`). */
case class ProfileSelector(scopes: List[String] = Nil) derives JsonObject
