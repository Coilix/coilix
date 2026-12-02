package dev.coilix.keycloak.admin
package model

import dev.coilix.json.EncoderObject

/** A group to create at the top or under a parent (`GroupRepresentation` of `POST /groups`). */
case class NewGroup(name: String, description: Option[String] = None, attributes: Map[String, List[String]] = Map.empty)
    derives EncoderObject
