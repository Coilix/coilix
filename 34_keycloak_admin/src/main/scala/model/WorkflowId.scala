package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.ValueType

/** The id of a workflow of a realm. */
@ValueType
case class WorkflowId(value: String) {
  require(value.nonEmpty, "WorkflowId cannot be empty")
}
