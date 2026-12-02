package dev.coilix.keycloak.admin

/**
 * A page of a list call.
 *
 * @param first
 *   how many results to skip
 * @param max
 *   the most results to return; without it Keycloak uses its own limit, such as 100 users
 */
case class Page(first: Option[Int] = None, max: Option[Int] = None) {

  /** The query parameters `first` and `max`. */
  def parameters: List[(String, Option[String])] = List("first" -> first.map(_.toString), "max" -> max.map(_.toString))
}

/** Common pages. */
object Page {

  /** The page of `size` results that starts at `first`. */
  def of(first: Int, size: Int): Page = Page(Some(first), Some(size))
}
