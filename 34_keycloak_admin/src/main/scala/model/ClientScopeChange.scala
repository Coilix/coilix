package dev.coilix.keycloak.admin
package model

import dev.coilix.json.EncoderObject

/** A change of a client scope (`ClientScopeRepresentation` of `PUT`); Keycloak keeps every field the change leaves empty. */
case class ClientScopeChange(
  name:        Option[String]              = None,
  description: Option[String]              = None,
  attributes:  Option[Map[String, String]] = None
) derives EncoderObject
