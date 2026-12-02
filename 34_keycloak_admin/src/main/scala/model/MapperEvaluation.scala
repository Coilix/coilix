package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/**
 * A protocol mapper that applies to the tokens of a client with given scopes (`ProtocolMapperEvaluationRepresentation`).
 *
 * @param containerType
 *   whether the mapper belongs to the `client` or a `client-scope`
 */
case class MapperEvaluation(
  mapperId:       String,
  mapperName:     String,
  containerId:    Option[String] = None,
  containerName:  Option[String] = None,
  containerType:  Option[String] = None,
  protocolMapper: Option[String] = None
) derives DecoderObject
