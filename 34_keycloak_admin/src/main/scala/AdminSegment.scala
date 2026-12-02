package dev.coilix.keycloak.admin

/** One segment of an Admin API path: fixed text, or a named value such as the id of a user. */
enum AdminSegment {

  /** A segment that is the same in every call, such as `users`. */
  case Fixed(name: String)

  /** A segment filled with `value`, shown as `{name}` in the template. */
  case Value(name: String, value: String)

  /** How the segment appears in the template of the operation. */
  def template: String =
    this match {
      case Fixed(name)    => name
      case Value(name, _) => s"{$name}"
    }

  /** The text sent in the path, before percent-encoding. */
  def text: String =
    this match {
      case Fixed(name)     => name
      case Value(_, value) => value
    }
}
