package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * How one policy or permission decided in an evaluation, with the policies it depends on (`PolicyResultRepresentation`).
 *
 * @param scopes
 *   the scopes the policy granted
 */
case class PolicyDecision(
  policy:             PolicySummary,
  status:             DecisionEffect,
  associatedPolicies: List[PolicyDecision] = Nil,
  scopes:             List[String]         = Nil,
  resourceType:       Option[String]       = None
) derives JsonObject
