package dev.coilix.keycloak.admin
package model

import dev.coilix.json.EncoderObject

/**
 * A request to evaluate the policies of a resource server for a user or a client, as the admin console does
 * (`PolicyEvaluationRequest`).
 *
 * @param userId
 *   the user whose access to evaluate
 * @param clientId
 *   the client the user signs in to, by id
 * @param roleIds
 *   roles to evaluate as if the user had them, by name
 * @param resources
 *   the resources with the scopes to evaluate, by id; all resources when empty
 * @param context
 *   attributes of the evaluation context, such as `attributes` by name
 * @param entitlements
 *   whether to evaluate as for an entitlement request, without permission tickets
 */
case class PolicyEvaluation(
  userId:       Option[String]                   = None,
  clientId:     Option[String]                   = None,
  roleIds:      List[String]                     = Nil,
  resources:    List[EvaluatedResource]          = Nil,
  resourceType: Option[String]                   = None,
  context:      Map[String, Map[String, String]] = Map("attributes" -> Map.empty),
  entitlements: Boolean                          = false
) derives EncoderObject
