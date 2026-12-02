package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * A step of a workflow (`WorkflowStepRepresentation`), such as `notify-user` or `disable-user`.
 *
 * @param uses
 *   the kind of step
 * @param after
 *   how long after the previous step it runs, such as `30d`
 * @param settings
 *   the settings of the step (`with`), such as `message`
 * @param id
 *   the id Keycloak gives the step
 * @param scheduledAt
 *   when it runs for a resource, in milliseconds since the epoch, in the workflows scheduled for that resource
 * @param status
 *   whether it ran for that resource
 */
case class WorkflowStep(
  uses:        String,
  after:       Option[String]      = None,
  settings:    Map[String, String] = Map.empty,
  id:          Option[String]      = None,
  scheduledAt: Option[Long]        = None,
  status:      Option[StepStatus]  = None
)

/** Reads and writes [[dev.coilix.keycloak.admin.model.WorkflowStep]] with the field names of Keycloak. */
object WorkflowStep {

  /** `settings` as `with` and `scheduledAt` as `scheduled-at`. */
  given JsonObject[WorkflowStep] =
    RenamedFields(JsonObject.derived[WorkflowStep], "settings" -> "with", "scheduledAt" -> "scheduled-at")
}
