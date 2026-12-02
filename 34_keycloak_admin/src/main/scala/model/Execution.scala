package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * An execution of a flow by its id (`AuthenticationExecutionRepresentation`). A new execution has no id and names its
 * `parentFlow`.
 *
 * @param parentFlow
 *   the id of the flow the execution belongs to
 * @param flowId
 *   the id of the subflow, when the execution is one
 * @param requirement
 *   `REQUIRED`, `ALTERNATIVE`, `CONDITIONAL` or `DISABLED`
 */
case class Execution(
  id:                  Option[String]                    = None,
  authenticator:       Option[String]                    = None,
  authenticatorConfig: Option[String]                    = None,
  authenticatorFlow:   Boolean                           = false,
  requirement:         Option[AuthenticationRequirement] = None,
  priority:            Option[Int]                       = None,
  flowId:              Option[String]                    = None,
  parentFlow:          Option[String]                    = None
) derives JsonObject
