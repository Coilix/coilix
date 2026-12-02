package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * When a workflow runs for the resources that exist already, rather than on an event (`WorkflowScheduleRepresentation`).
 *
 * @param after
 *   how long after the workflow is created, such as `1d`
 * @param batchSize
 *   how many resources one run takes
 */
case class WorkflowSchedule(after: Option[String] = None, batchSize: Option[Int] = None)

/** Reads and writes [[dev.coilix.keycloak.admin.model.WorkflowSchedule]] with the field names of Keycloak. */
object WorkflowSchedule {

  /** `batchSize` as `batch-size`. */
  given JsonObject[WorkflowSchedule] = RenamedFields(JsonObject.derived[WorkflowSchedule], "batchSize" -> "batch-size")
}
