package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/**
 * One key of a realm (`KeyMetadataRepresentation`).
 *
 * @param kid
 *   the key id that tokens name in their header
 * @param status
 *   `ACTIVE`, `PASSIVE` or `DISABLED`
 * @param use
 *   `SIG` or `ENC`
 * @param validTo
 *   when the certificate expires, in epoch milliseconds
 */
case class RealmKey(
  providerId:       Option[String] = None,
  providerPriority: Option[Long]   = None,
  kid:              String,
  status:           Option[String] = None,
  `type`:           Option[String] = None,
  algorithm:        Option[String] = None,
  publicKey:        Option[String] = None,
  certificate:      Option[String] = None,
  use:              Option[String] = None,
  validTo:          Option[Long]   = None
) derives DecoderObject
