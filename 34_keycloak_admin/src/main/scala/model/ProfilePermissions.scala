package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/** Who may view and edit an attribute of the user profile, `admin` and `user` (`UPAttributePermissions`). */
case class ProfilePermissions(view: List[String] = Nil, edit: List[String] = Nil) derives JsonObject
