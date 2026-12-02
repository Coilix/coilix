package dev.coilix.keycloak.admin
package model

import dev.coilix.json.EncoderObject

/** A change of a group (`GroupRepresentation` of `PUT /groups/{group-id}`); Keycloak keeps every field the change leaves empty. */
case class GroupChange(
  name:        Option[String]                    = None,
  description: Option[String]                    = None,
  attributes:  Option[Map[String, List[String]]] = None
) derives EncoderObject
