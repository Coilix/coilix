package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * A workflow of a realm (`WorkflowRepresentation`): steps Keycloak runs for a user after an event, such as disabling accounts
 * that were not used for a time. Needs the preview feature `workflows`.
 *
 * @param id
 *   the id; empty in a workflow to create
 * @param on
 *   the event that starts it, such as `user_created` or `user_authenticated`
 * @param condition
 *   the condition a resource must meet (`if`), such as `has-role("admin")`
 * @param settings
 *   the settings of the workflow (`with`)
 * @param state
 *   the problems Keycloak found, when it found any
 */
case class Workflow(
  name:        String,
  on:          Option[String]              = None,
  steps:       List[WorkflowStep]          = Nil,
  enabled:     Option[Boolean]             = None,
  condition:   Option[String]              = None,
  schedule:    Option[WorkflowSchedule]    = None,
  concurrency: Option[WorkflowConcurrency] = None,
  settings:    Map[String, String]         = Map.empty,
  state:       Option[WorkflowState]       = None,
  id:          Option[WorkflowId]          = None
)

/** Reads and writes [[dev.coilix.keycloak.admin.model.Workflow]] with the field names of Keycloak. */
object Workflow {

  /** `condition` as `if` and `settings` as `with`. */
  given JsonObject[Workflow] = RenamedFields(JsonObject.derived[Workflow], "condition" -> "if", "settings" -> "with")
}
