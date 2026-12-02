package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * An execution of a flow as a realm export lists it (`AuthenticationExecutionExportRepresentation`).
 *
 * @param authenticator
 *   the id of the authenticator, unless the execution is a subflow
 * @param flowAlias
 *   the alias of the subflow, when the execution is one
 * @param requirement
 *   `REQUIRED`, `ALTERNATIVE`, `CONDITIONAL` or `DISABLED`
 */
case class FlowExecutionExport(
  authenticatorConfig: Option[String]                    = None,
  authenticator:       Option[String]                    = None,
  authenticatorFlow:   Boolean                           = false,
  requirement:         Option[AuthenticationRequirement] = None,
  priority:            Option[Int]                       = None,
  flowAlias:           Option[String]                    = None,
  userSetupAllowed:    Boolean                           = false
) derives JsonObject
