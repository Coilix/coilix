package dev.coilix.keycloak.admin
package model

import dev.coilix.json.EncoderObject

/** A role to create (`RoleRepresentation` of `POST /roles`). */
case class NewRole(
  name:        String,
  description: Option[String]            = None,
  attributes:  Map[String, List[String]] = Map.empty
) derives EncoderObject
