package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/** Whether a scheduled step of a workflow has run for a resource. */
@Enumerated
enum StepStatus {
  @EnumName("PENDING") case Pending
  @EnumName("COMPLETED") case Completed
}
