package dev.coilix.keycloak.admin

/**
 * An Admin API operation by its method and path template, such as `GET /admin/realms/{realm}/users/{user-id}`. Errors and logs
 * name the operation instead of the path, so they never repeat a user name, an e-mail or another value of the request.
 *
 * @param method
 *   the HTTP method
 * @param template
 *   the path with its parameters named, not filled in
 */
case class AdminOperation(method: AdminMethod, template: String) {

  override def toString: String = s"${method.name} $template"
}
