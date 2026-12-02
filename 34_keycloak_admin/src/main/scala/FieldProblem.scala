package dev.coilix.keycloak.admin

/**
 * A field that Keycloak refused, such as an attribute of the user profile.
 *
 * @param field
 *   the name of the field, such as `email`
 * @param message
 *   the message key or text of Keycloak, such as `invalidEmailMessage`
 * @param params
 *   the parameters of the message
 */
case class FieldProblem(field: String, message: String, params: List[String] = Nil)
