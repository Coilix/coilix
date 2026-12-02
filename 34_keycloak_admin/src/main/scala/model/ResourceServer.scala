package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject
import io.circe.Json

/**
 * The authorization settings of a client with authorization services (`ResourceServerRepresentation`). Its export also holds
 * the resources, policies and scopes, referring to each other by name, and can be imported into another client.
 *
 * @param clientId
 *   the id of the client
 * @param allowRemoteResourceManagement
 *   whether the client may manage its resources through the protection API
 * @param decisionStrategy
 *   how the permissions of a resource make one decision
 * @param authorizationSchema
 *   the resource types of the fine-grained admin permissions, for the realm admin client
 */
case class ResourceServer(
  id:                            Option[String]              = None,
  clientId:                      Option[String]              = None,
  name:                          Option[String]              = None,
  allowRemoteResourceManagement: Boolean                     = false,
  policyEnforcementMode:         PolicyEnforcementMode       = PolicyEnforcementMode.Enforcing,
  decisionStrategy:              DecisionStrategy            = DecisionStrategy.Unanimous,
  resources:                     List[AuthorizationResource] = Nil,
  policies:                      List[PolicySummary]         = Nil,
  scopes:                        List[AuthorizationScope]    = Nil,
  authorizationSchema:           Option[Json]                = None
) derives JsonObject
