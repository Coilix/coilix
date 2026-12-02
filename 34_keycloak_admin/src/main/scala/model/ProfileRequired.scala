package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/** Who must fill an attribute of the user profile: users with `roles`, in requests with `scopes` (`UPAttributeRequired`). */
case class ProfileRequired(roles: List[String] = Nil, scopes: List[String] = Nil) derives JsonObject
