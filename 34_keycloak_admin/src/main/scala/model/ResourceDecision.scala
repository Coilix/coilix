package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * The decision of an evaluation for one resource, with the permissions that made it (`EvaluationResultRepresentation`).
 *
 * @param policies
 *   the permissions that apply to the resource
 */
case class ResourceDecision(
  resource:      Option[AuthorizationResource] = None,
  scopes:        List[AuthorizationScope]      = Nil,
  policies:      List[PolicyDecision]          = Nil,
  status:        DecisionEffect,
  allowedScopes: List[AuthorizationScope]      = Nil,
  deniedScopes:  List[AuthorizationScope]      = Nil
) derives JsonObject
