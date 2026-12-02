package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/**
 * A stored credential of a user, without its secret (`CredentialRepresentation` of `GET /users/{user-id}/credentials`).
 *
 * @param type
 *   the type, such as `password` or `otp`
 * @param credentialData
 *   the public data of the credential as JSON text, such as the algorithm
 */
case class Credential(
  id:             String,
  `type`:         CredentialType,
  userLabel:      Option[String] = None,
  createdDate:    Option[Long]   = None,
  priority:       Option[Int]    = None,
  credentialData: Option[String] = None,
  federationLink: Option[String] = None
) derives DecoderObject
