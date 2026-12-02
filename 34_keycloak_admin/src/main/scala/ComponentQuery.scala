package dev.coilix.keycloak.admin

/**
 * The filters of the components of a realm (`GET /components`). Filters left empty are not sent.
 *
 * @param parent
 *   the id of the realm or of the component whose children to list
 * @param type
 *   the kind, such as `org.keycloak.storage.UserStorageProvider`
 */
case class ComponentQuery(
  name:       Option[String] = None,
  parent:     Option[String] = None,
  providerId: Option[String] = None,
  `type`:     Option[String] = None
) {

  /** The filters as query parameters. */
  def parameters: List[(String, Option[String])] =
    List("name" -> name, "parent" -> parent, "providerId" -> providerId, "type" -> `type`)
}
