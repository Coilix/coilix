package dev.coilix.keycloak.admin

/**
 * A path of the Admin API built from segments. Each segment is percent-encoded as a whole when sent, so a name with `/`, `%` or
 * a space never reaches another endpoint, and a value that a server would collapse or resolve (empty, `.`, `..`) stops the
 * request before it is sent.
 *
 * ```scala
 * AdminPath.realm("shop") / "users" / ("user-id", userId.value)
 * ```
 */
case class AdminPath(segments: Vector[AdminSegment]) {

  /** This path followed by the fixed segment `text`. */
  def /(text: String): AdminPath = AdminPath(segments :+ AdminSegment.Fixed(text))

  /** This path followed by the value of the named parameter. */
  def /(parameter: (String, String)): AdminPath = AdminPath(segments :+ AdminSegment.Value(parameter._1, parameter._2))

  /** The path with its parameters named, such as `/admin/realms/{realm}/users`. */
  def template: String = segments.map(_.template).mkString("/", "/", "")

  /** The first value that cannot be sent as one segment, with the name of its parameter. */
  def unsendable: Option[(String, String)] =
    segments.collectFirst {
      case AdminSegment.Value(name, value) if AdminPath.Unsendable.contains(value) => name -> value
    }
}

/** The roots of the Admin API. */
object AdminPath {

  private val Unsendable: Set[String] = Set("", ".", "..")

  /** `/admin/serverinfo`. */
  val serverInfo: AdminPath = AdminPath(Vector(AdminSegment.Fixed("admin"), AdminSegment.Fixed("serverinfo")))

  /** `/admin/realms`. */
  val realms: AdminPath = AdminPath(Vector(AdminSegment.Fixed("admin"), AdminSegment.Fixed("realms")))

  /** `/admin/realms/{realm}` for the realm `name`. */
  def realm(name: String): AdminPath = realms / ("realm" -> name)
}
