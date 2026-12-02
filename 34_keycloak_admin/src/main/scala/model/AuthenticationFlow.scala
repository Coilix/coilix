package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * An authentication flow, such as `browser` (`AuthenticationFlowRepresentation`). A new flow has no id.
 *
 * @param providerId
 *   `basic-flow`, or `form-flow` for a form such as the registration form
 * @param topLevel
 *   whether the flow can be bound to the realm or a client, rather than being a subflow
 * @param builtIn
 *   whether Keycloak made the flow; built-in flows cannot be changed, only copied
 * @param authenticationExecutions
 *   the executions of the flow as a realm export lists them
 */
case class AuthenticationFlow(
  id:                       Option[String]            = None,
  alias:                    String,
  description:              Option[String]            = None,
  providerId:               FlowType                  = FlowType.Basic,
  topLevel:                 Boolean                   = true,
  builtIn:                  Boolean                   = false,
  authenticationExecutions: List[FlowExecutionExport] = Nil
) derives JsonObject
