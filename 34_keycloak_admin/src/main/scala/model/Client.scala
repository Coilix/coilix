package dev.coilix.keycloak.admin
package model

import dev.coilix.config.valuetype.Secret
import dev.coilix.json.DecoderObject

/**
 * A client as the Admin API returns it (`ClientRepresentation`), without its authorization settings and deprecated fields.
 * The secret and the registration access token are `Secret`, so they never show in logs.
 *
 * @param id
 *   the internal id of the client, used in paths
 * @param clientId
 *   the id applications use in OAuth requests
 * @param type
 *   the client type of the realm, if the realm uses client types
 * @param attributes
 *   the protocol settings, such as `pkce.code.challenge.method`
 * @param access
 *   what the signed-in client may do with the client, such as `configure`
 */
case class Client(
  id:                                 ClientUuid,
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
  secret:                             Option[Secret]                  = None,
  registrationAccessToken:            Option[Secret]                  = None,
  redirectUris:                       Option[List[String]]            = None,
  webOrigins:                         Option[List[String]]            = None,
  notBefore:                          Option[Int]                     = None,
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
  registeredNodes:                    Option[Map[String, Int]]        = None,
  protocolMappers:                    Option[List[ProtocolMapper]]    = None,
  defaultClientScopes:                Option[List[String]]            = None,
  optionalClientScopes:               Option[List[String]]            = None,
  access:                             Option[Map[String, Boolean]]    = None,
  origin:                             Option[String]                  = None
) derives DecoderObject
