package dev.coilix.keycloak.admin

/** The HTTP methods of the Admin API. */
enum AdminMethod {

  case Get

  case Post

  case Put

  case Delete

  /** The name of the method on the wire, such as `GET`. */
  def name: String = toString.toUpperCase
}
