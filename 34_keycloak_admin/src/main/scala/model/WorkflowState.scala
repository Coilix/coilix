package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/** The problems Keycloak found in a workflow (`WorkflowStateRepresentation`). */
case class WorkflowState(errors: List[String] = Nil) derives JsonObject
