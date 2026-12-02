package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * A client to create (`ClientRepresentation` of `POST /clients`). Fields left empty get the defaults of Keycloak; a
 * confidential client gets a generated secret, read with `clients.secret`.
 *
 * @param clientId
 *   the id applications use in OAuth requests
 */
case class NewClient(
  clientId:                           String,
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
) derives JsonObject
