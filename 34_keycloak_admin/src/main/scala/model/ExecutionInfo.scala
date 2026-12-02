package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * An execution as the admin console lists it in a flow (`AuthenticationExecutionInfoRepresentation`). Changing the
 * requirement of an execution sends this back with the new `requirement`.
 *
 * @param requirementChoices
 *   the requirements the execution allows
 * @param authenticationConfig
 *   the id of its configuration, if it has one
 * @param level
 *   how deep the execution is nested in subflows
 * @param index
 *   its position among its siblings
 */
case class ExecutionInfo(
  id:                   String,
  requirement:          Option[AuthenticationRequirement] = None,
  displayName:          Option[String]                    = None,
  alias:                Option[String]                    = None,
  description:          Option[String]                    = None,
  requirementChoices:   List[String]                      = Nil,
  configurable:         Boolean                           = false,
  authenticationFlow:   Boolean                           = false,
  providerId:           Option[String]                    = None,
  authenticationConfig: Option[String]                    = None,
  flowId:               Option[String]                    = None,
  level:                Int                               = 0,
  index:                Int                               = 0,
  priority:             Option[Int]                       = None
) derives JsonObject
