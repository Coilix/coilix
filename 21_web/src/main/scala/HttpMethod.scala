package dev.coilix.web

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/** The method of an HTTP request, named in the configuration as in HTTP, such as `GET`, regardless of letter case. */
@Enumerated(ignoreCase = true)
enum HttpMethod {

  /** Reads a resource. */
  @EnumName("GET") case Get

  /** Creates a resource or runs an action. */
  @EnumName("POST") case Post

  /** Replaces a resource. */
  @EnumName("PUT") case Put

  /** Changes part of a resource. */
  @EnumName("PATCH") case Patch

  /** Removes a resource. */
  @EnumName("DELETE") case Delete

  /** Asks which methods a resource allows, such as a CORS preflight. */
  @EnumName("OPTIONS") case Options

  /** Reads the headers of a resource without its body. */
  @EnumName("HEAD") case Head

  /** The name of the method in HTTP, such as `GET`. */
  def name: String = toString.toUpperCase
}

/** Reading methods. */
object HttpMethod {

  /** The method with the name, ignoring case. */
  def named(name: String): Option[HttpMethod] = values.find(_.name.equalsIgnoreCase(name))
}
