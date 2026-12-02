package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.UserId
import dev.coilix.keycloak.admin.model.Workflow
import dev.coilix.keycloak.admin.model.WorkflowId

/**
 * The workflows of a realm (`/admin/realms/{realm}/workflows`), which run steps for users after events, such as notifying and
 * then disabling accounts nobody used. They need the preview feature `workflows` of Keycloak; without it calls end with
 * `NotFound`.
 *
 * @param client
 *   sends the calls
 * @param realm
 *   the path of the realm
 */
case class WorkflowsApi(client: KeycloakAdminClient, realm: AdminPath) {

  private val workflows: AdminPath = realm / "workflows"

  /** The workflows whose name contains `search`, or equals it with `exact`, one page. */
  def list(search: Option[String] = None, exact: Boolean = false, page: Page = Page()): EitherIO[KeycloakError, List[Workflow]] =
    client.send(
      AdminRequest
        .read[List[Workflow]](AdminMethod.Get, workflows)
        .search(search)
        .withQuery("exact" -> Option.when(exact)("true"))
        .paged(page)
    )

  /** Creates `workflow` and returns its id; `Invalid` when a step names an unknown kind. */
  def create(workflow: Workflow): EitherIO[KeycloakError, WorkflowId] =
    client.send(AdminRequest.create(workflows, WorkflowId(_)).withJson(workflow.copy(id = None, state = None)))

  /** The workflow `id`. */
  def get(id: WorkflowId): EitherIO[KeycloakError, Workflow] =
    client.send(AdminRequest.read[Workflow](AdminMethod.Get, path(id)).withQuery("includeId" -> Some("true")))

  /** Replaces the workflow `id` with `changed`. */
  def update(id: WorkflowId, changed: Workflow): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, path(id)).withJson(changed.copy(id = Some(id), state = None)))

  /** Deletes the workflow `id` and what it scheduled. */
  def delete(id: WorkflowId): EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, path(id)))

  /** Starts the workflow `id` for the user `user` now, or not before `notBefore`, such as `10d`. */
  def activate(id: WorkflowId, user: UserId, notBefore: Option[String] = None): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, userPath(id, "activate", user)).withQuery("notBefore" -> notBefore))

  /** Stops the workflow `id` for the user `user` and drops its scheduled steps. */
  def deactivate(id: WorkflowId, user: UserId): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, userPath(id, "deactivate", user)))

  /** The workflows that run for the user `user`, each with when its steps run and whether they ran. */
  def scheduled(user: UserId): EitherIO[KeycloakError, List[Workflow]] =
    client.send(AdminRequest.read[List[Workflow]](AdminMethod.Get, workflows / "scheduled" / ("resource-id" -> user.value)))

  /** Moves the resources that run the step `from` to the step `to`, after the steps of a workflow changed. */
  def migrate(from: String, to: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, workflows / "migrate").withQuery("from" -> Some(from), "to" -> Some(to)))

  private def path(id: WorkflowId): AdminPath = workflows / ("id" -> id.value)

  private def userPath(id: WorkflowId, action: String, user: UserId): AdminPath =
    path(id) / action / ("type" -> "USERS") / ("resourceId" -> user.value)
}
