package dev.coilix.web

import cats.effect.IO
import fs2.Stream
import java.nio.charset.StandardCharsets

/**
 * An HTTP response as Coilix sees it, independent of the server library, for filters.
 *
 * @param status
 *   the status
 * @param headers
 *   the headers by lower-case name
 * @param body
 *   the bytes of the body
 */
case class HttpResponse(status: Status, headers: Map[String, String] = Map.empty, body: Stream[IO, Byte] = Stream.empty) {

  /** The value of the header, ignoring the case of its name. */
  def header(name: String): Option[String] = headers.get(name.toLowerCase)

  /** This response with the header set. */
  def withHeader(name: String, value: String): HttpResponse = copy(headers = headers.updated(name.toLowerCase, value))

  /** This response with the headers set. */
  def withHeaders(added: Map[String, String]): HttpResponse =
    added.foldLeft(this)((response, header) => response.withHeader(header._1, header._2))
}

/** Building responses. */
object HttpResponse {

  /** A response with the bytes as its body in the media type. */
  def bytes(status: Status, mediaType: String, content: Array[Byte]): HttpResponse =
    HttpResponse(status, Map("content-type" -> mediaType), Stream.chunk(fs2.Chunk.array(content)))

  /** A response with the text as its body in `text/plain`. */
  def text(status: Status, content: String): HttpResponse =
    bytes(status, "text/plain; charset=utf-8", content.getBytes(StandardCharsets.UTF_8))
}
