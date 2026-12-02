package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * What happens when the event of a workflow comes again for a resource it runs for (`WorkflowConcurrencyRepresentation`).
 *
 * @param cancelInProgress
 *   a condition that cancels the running workflow, or `true`
 * @param restartInProgress
 *   a condition that restarts it from the first step, or `true`
 */
case class WorkflowConcurrency(cancelInProgress: Option[String] = None, restartInProgress: Option[String] = None)

/** Reads and writes [[dev.coilix.keycloak.admin.model.WorkflowConcurrency]] with the field names of Keycloak. */
object WorkflowConcurrency {

  /** `cancelInProgress` as `cancel-in-progress` and `restartInProgress` as `restart-in-progress`. */
  given JsonObject[WorkflowConcurrency] = RenamedFields(
    JsonObject.derived[WorkflowConcurrency],
    "cancelInProgress"  -> "cancel-in-progress",
    "restartInProgress" -> "restart-in-progress"
  )
}
