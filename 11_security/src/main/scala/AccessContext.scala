package dev.coilix.security

/**
 * What a [[dev.coilix.security.PermissionResolver]] knows about the request beside its principal, such as the headers of an
 * HTTP request, for example the organization the user acts for.
 *
 * @param attributes
 *   the values of the request by name, with lower-case names for HTTP headers
 */
case class AccessContext(attributes: Map[String, String] = Map.empty) {

  /** The value of the attribute, if the request has it. */
  def attribute(name: String): Option[String] = attributes.get(name)
}
