package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * A policy or a permission as lists and searches show it (`PolicyRepresentation`): its rule only as Keycloak keeps it in
 * `config`. [[dev.coilix.keycloak.admin.PoliciesApi.get]] reads the whole [[dev.coilix.keycloak.admin.model.Policy]].
 *
 * @param type
 *   the type, such as `role`, `aggregate` or `scope`
 * @param owner
 *   the id of the user who owns a policy of a user-managed resource
 * @param resourceType
 *   the type of the resources a resource-based permission covers
 * @param resources
 *   the names of the resources, in an evaluation
 * @param scopes
 *   the names of the scopes, in an evaluation
 * @param config
 *   the rule, each setting a string, some of them JSON
 */
case class PolicySummary(
  id:               Option[String]      = None,
  name:             String,
  description:      Option[String]      = None,
  `type`:           PolicyType,
  logic:            PolicyLogic         = PolicyLogic.Positive,
  decisionStrategy: DecisionStrategy    = DecisionStrategy.Unanimous,
  owner:            Option[String]      = None,
  resourceType:     Option[String]      = None,
  resources:        List[String]        = Nil,
  scopes:           List[String]        = Nil,
  policies:         List[String]        = Nil,
  config:           Map[String, String] = Map.empty
) derives JsonObject
