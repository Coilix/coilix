package dev.coilix.keycloak.admin
package model

import dev.coilix.config.valuetype.Secret
import dev.coilix.json.DecoderObject

/**
 * A key pair or certificate of a client, such as its JWT signing key (`CertificateRepresentation`).
 *
 * @param privateKey
 *   the private key, only in the answer that generates the pair
 * @param certificate
 *   the certificate in PEM without its header
 * @param jwks
 *   the public keys as a JSON Web Key Set
 */
case class ClientCertificate(
  privateKey:  Option[Secret] = None,
  publicKey:   Option[String] = None,
  certificate: Option[String] = None,
  kid:         Option[String] = None,
  jwks:        Option[String] = None
) derives DecoderObject
