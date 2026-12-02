package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.Component
import dev.coilix.keycloak.admin.model.ComponentType

/**
 * The components of a realm (`/admin/realms/{realm}/components`): user federations and their mappers, key providers, client
 * registration policies and other pluggable parts.
 *
 * @param client
 *   sends the calls
 * @param realm
 *   the path of the realm
 */
case class ComponentsApi(client: KeycloakAdminClient, realm: AdminPath) {

  private val components: AdminPath = realm / "components"

  /** The components that match `query`. */
  def list(query: ComponentQuery = ComponentQuery()): EitherIO[KeycloakError, List[Component]] =
    client.send(AdminRequest.read[List[Component]](AdminMethod.Get, components).withQuery(query.parameters*))

  /** Creates `component` and returns its id. */
  def create(component: Component): EitherIO[KeycloakError, String] =
    client.send(AdminRequest.create(components, identity).withJson(component.copy(id = None)))

  /** The component `id`. */
  def get(id: String): EitherIO[KeycloakError, Component] =
    client.send(AdminRequest.read[Component](AdminMethod.Get, component(id)))

  /** Replaces the component `id` with `changed`, usually one read and copied. */
  def update(id: String, changed: Component): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, component(id)).withJson(changed.copy(id = Some(id))))

  /** Deletes the component `id` with its children, such as the mappers of a federation. */
  def delete(id: String): EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, component(id)))

  /** The implementations the children of the component `id` of kind `kind` can use, such as the LDAP mapper types. */
  def subComponentTypes(id: String, kind: String): EitherIO[KeycloakError, List[ComponentType]] =
    client.send(AdminRequest.read[List[ComponentType]](AdminMethod.Get, component(id) / "sub-component-types").withQuery("type" ->
      Some(kind)))

  private def component(id: String): AdminPath = components / ("id" -> id)
}
