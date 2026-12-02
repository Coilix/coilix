package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/** Who made a change through the Admin API (`AuthDetailsRepresentation`). */
case class AuthDetails(
  realmId:   Option[String] = None,
  clientId:  Option[String] = None,
  userId:    Option[UserId] = None,
  ipAddress: Option[String] = None
) derives DecoderObject
