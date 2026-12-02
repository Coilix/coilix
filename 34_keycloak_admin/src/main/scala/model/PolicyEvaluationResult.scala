package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject
import io.circe.Json

/**
 * The outcome of a [[dev.coilix.keycloak.admin.model.PolicyEvaluation]] (`PolicyEvaluationResponse`).
 *
 * @param results
 *   the decision for each resource
 * @param rpt
 *   the claims of the requesting party token the user would get
 */
case class PolicyEvaluationResult(
  results:      List[ResourceDecision] = Nil,
  entitlements: Boolean                = false,
  status:       DecisionEffect,
  rpt:          Option[Json]           = None
) derives JsonObject
