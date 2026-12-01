package dev.coilix.web

/**
 * A response received by the [[dev.coilix.web.WebTestClient]].
 *
 * @param status
 *   the status
 * @param headers
 *   the headers by lower-case name
 * @param body
 *   the body as text
 */
case class TestResponse(status: Status, headers: Map[String, String], body: String) {

  /** The value of the header, ignoring the case of its name. */
  def header(name: String): Option[String] = headers.get(name.toLowerCase)
}
