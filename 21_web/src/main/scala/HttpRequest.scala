package dev.coilix.web

import cats.effect.IO
import fs2.Stream

/**
 * An HTTP request as Coilix sees it, independent of the server library, for filters and endpoints.
 *
 * @param method
 *   the method
 * @param path
 *   the path without the query, such as `/vehicles/WVW1`
 * @param query
 *   the values of each query parameter
 * @param headers
 *   the headers by lower-case name, repeated headers joined with `,`
 * @param body
 *   the bytes of the body, read once
 */
case class HttpRequest(
  method:  HttpMethod,
  path:    String,
  query:   Map[String, List[String]] = Map.empty,
  headers: Map[String, String]       = Map.empty,
  body:    Stream[IO, Byte]          = Stream.empty
) {

  /** The value of the header, ignoring the case of its name. */
  def header(name: String): Option[String] = headers.get(name.toLowerCase)

  /** This request with the header set. */
  def withHeader(name: String, value: String): HttpRequest = copy(headers = headers.updated(name.toLowerCase, value))
}
