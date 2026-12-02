package com.example
package keycloak

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.KeycloakAdminClient
import dev.coilix.keycloak.admin.KeycloakError
import dev.coilix.keycloak.admin.WorkflowsApi
import dev.coilix.keycloak.admin.model.StepStatus
import dev.coilix.keycloak.admin.model.UserId
import dev.coilix.keycloak.admin.model.Workflow
import dev.coilix.keycloak.admin.model.WorkflowId
import dev.coilix.keycloak.admin.model.WorkflowStep

final class DormantAccounts(client: KeycloakAdminClient) {
  private def workflows: WorkflowsApi = client.realm("staff").workflows

  def start: EitherIO[KeycloakError, WorkflowId] =
    workflows.create(Workflow(
      "disable-dormant",
      on    = Some("user_created"),
      steps = List(
        WorkflowStep("notify-user", after  = Some("30d"), settings = Map("message" -> "Sign in to keep your account")),
        WorkflowStep("disable-user", after = Some("30d"))
      )
    ))

  def pendingSteps(user: UserId): EitherIO[KeycloakError, List[String]] =
    workflows.scheduled(user).map(_.flatMap(_.steps).filter(_.status.contains(StepStatus.Pending)).map(_.uses))

  def exempt(id: WorkflowId, user: UserId): EitherIO[KeycloakError, Unit] = workflows.deactivate(id, user)
}
