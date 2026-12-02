package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/** What a user allowed a client (`UserConsentRepresentation`). */
case class UserConsent(
  clientId:            String,
  grantedClientScopes: List[String] = Nil,
  grantedRealmRoles:   List[String] = Nil,
  createdDate:         Option[Long] = None,
  lastUpdatedDate:     Option[Long] = None
) derives DecoderObject
