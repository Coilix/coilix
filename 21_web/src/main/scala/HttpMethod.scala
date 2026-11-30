package dev.coilix.web

/** The method of an HTTP request. */
enum HttpMethod {

  /** Reads a resource. */
  case Get

  /** Creates a resource or runs an action. */
  case Post

  /** Replaces a resource. */
  case Put

  /** Changes part of a resource. */
  case Patch

  /** Removes a resource. */
  case Delete

  /** Asks which methods a resource allows, such as a CORS preflight. */
  case Options

  /** Reads the headers of a resource without its body. */
  case Head

  /** The name of the method in HTTP, such as `GET`. */
  def name: String = toString.toUpperCase
}

/** Reading methods. */
object HttpMethod {

  /** The method with the name, ignoring case. */
  def named(name: String): Option[HttpMethod] = values.find(_.name.equalsIgnoreCase(name))
}
