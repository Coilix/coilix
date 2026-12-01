package dev.coilix.web

import cats.effect.IO
import dev.coilix.context.ApplicationContext
import fs2.Stream
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Calls the endpoints of a running context in memory, without a server or a port, through the same filters, access rules
 * and error handling as real requests:
 *
 * ```scala
 * WebTestClient.of(context).flatMap(_.get("/vehicles/WVW1", "Authorization" -> "Bearer token")).map { response =>
 *   assertEquals(response.status, Status.Ok)
 * }
 * ```
 *
 * @param handle
 *   the way of a request to the endpoints
 */
case class WebTestClient(handle: HttpRequest => IO[HttpResponse]) {

  /** Sends a `GET` request to the path, which may have a query. */
  def get(path: String, headers: (String, String)*): IO[TestResponse] = send(HttpMethod.Get, path, "", headers*)

  /** Sends a `POST` request with the text body. */
  def post(path: String, body: String, headers: (String, String)*): IO[TestResponse] = send(HttpMethod.Post, path, body, headers*)

  /** Sends a `PUT` request with the text body. */
  def put(path: String, body: String, headers: (String, String)*): IO[TestResponse] = send(HttpMethod.Put, path, body, headers*)

  /** Sends a `PATCH` request with the text body. */
  def patch(path: String, body: String, headers: (String, String)*): IO[TestResponse] =
    send(HttpMethod.Patch, path, body, headers*)

  /** Sends a `DELETE` request. */
  def delete(path: String, headers: (String, String)*): IO[TestResponse] = send(HttpMethod.Delete, path, "", headers*)

  /** Sends a request with the method, the path with an optional query, the text body and the headers. */
  def send(method: HttpMethod, path: String, body: String, headers: (String, String)*): IO[TestResponse] = {
    val (route, query) = path.split('?').toList match {
      case route :: query :: _ => (route, WebTestClient.queryOf(query))
      case parts               => (parts.headOption.getOrElse("/"), Map.empty[String, List[String]])
    }
    val request        = HttpRequest(
      method,
      route,
      query,
      headers.map((name, value) => name.toLowerCase -> value).toMap,
      Stream.emits(body.getBytes(StandardCharsets.UTF_8).toSeq)
    )
    handle(request).flatMap(response =>
      response.body.compile.to(Array).map(bytes =>
        TestResponse(response.status, response.headers, String(bytes, StandardCharsets.UTF_8))
      )
    )
  }
}

/** Creating test clients. */
object WebTestClient {

  /** The client of the endpoints of the started context. */
  def of(context: ApplicationContext): IO[WebTestClient] = context.getBean[WebServer].application.map(WebTestClient(_))

  private def queryOf(query: String): Map[String, List[String]] =
    query.split('&').toList.filter(_.nonEmpty).map(_.split(
      "=",
      2
    ).toList.map(URLDecoder.decode(_, StandardCharsets.UTF_8))).collect {
      case name :: value :: Nil => name -> value
      case name :: Nil          => name -> ""
    }.groupMap(_._1)(_._2)
}
