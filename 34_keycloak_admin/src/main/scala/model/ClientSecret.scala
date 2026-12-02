package dev.coilix.keycloak.admin
package model

import dev.coilix.config.valuetype.Secret
import dev.coilix.json.DecoderObject

/**
 * The secret of a confidential client (`CredentialRepresentation` of type `secret`). `toString` does not show it.
 *
 * @param value
 *   the secret
 */
case class ClientSecret(value: Secret) derives DecoderObject
