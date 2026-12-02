package dev.coilix.keycloak.admin
package model

import dev.coilix.json.EncoderObject

/**
 * A change of a client (`ClientRepresentation` of `PUT /clients/{client-uuid}`). Keycloak keeps every field the change leaves
 * empty; a set `attributes` is merged into the attributes of the client.
 */
case class ClientChange(
  clientId:                           Option[String]                  = None,
  name:                               Option[String]                  = None,
  description:                        Option[String]                  = None,
  `type`:                             Option[String]                  = None,
  rootUrl:                            Option[String]                  = None,
  adminUrl:                           Option[String]                  = None,
  baseUrl:                            Option[String]                  = None,
  surrogateAuthRequired:              Option[Boolean]                 = None,
  enabled:                            Option[Boolean]                 = None,
  alwaysDisplayInConsole:             Option[Boolean]                 = None,
  clientAuthenticatorType:            Option[ClientAuthenticatorType] = None,
  redirectUris:                       Option[List[String]]            = None,
  webOrigins:                         Option[List[String]]            = None,
  bearerOnly:                         Option[Boolean]                 = None,
  consentRequired:                    Option[Boolean]                 = None,
  standardFlowEnabled:                Option[Boolean]                 = None,
  implicitFlowEnabled:                Option[Boolean]                 = None,
  directAccessGrantsEnabled:          Option[Boolean]                 = None,
  serviceAccountsEnabled:             Option[Boolean]                 = None,
  authorizationServicesEnabled:       Option[Boolean]                 = None,
  publicClient:                       Option[Boolean]                 = None,
  frontchannelLogout:                 Option[Boolean]                 = None,
  protocol:                           Option[Protocol]                = None,
  attributes:                         Option[Map[String, String]]     = None,
  authenticationFlowBindingOverrides: Option[Map[String, String]]     = None,
  fullScopeAllowed:                   Option[Boolean]                 = None,
  nodeReRegistrationTimeout:          Option[Int]                     = None,
  protocolMappers:                    Option[List[ProtocolMapper]]    = None,
  defaultClientScopes:                Option[List[String]]            = None,
  optionalClientScopes:               Option[List[String]]            = None
) derives EncoderObject
