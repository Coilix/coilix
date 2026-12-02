package dev.coilix.keycloak.admin
package model

import dev.coilix.json.EncoderObject

/** A change of a role (`RoleRepresentation` of `PUT`); Keycloak keeps every field the change leaves empty. */
case class RoleChange(
  name:        Option[String]                    = None,
  description: Option[String]                    = None,
  attributes:  Option[Map[String, List[String]]] = None
) derives EncoderObject
