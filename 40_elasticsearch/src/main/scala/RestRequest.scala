package dev.coilix.elasticsearch

import io.circe.Json

/**
 * A request of the REST API of Elasticsearch.
 *
 * @param method
 *   the HTTP method, such as `GET` or `PUT`
 * @param path
 *   the path, such as `/orders/_doc/1`, with its parts already encoded
 * @param parameters
 *   the query parameters
 * @param body
 *   the JSON body, or the lines of a bulk request
 */
case class RestRequest(method: String, path: String, parameters: Map[String, String] = Map.empty, body: Option[RestBody] = None) {

  /** The same request with one more query parameter. */
  def withParameter(name: String, value: String): RestRequest = copy(parameters = parameters.updated(name, value))

  /** The same request with the parameter when `value` is defined. */
  def withParameter(name: String, value: Option[String]): RestRequest = value.fold(this)(withParameter(name, _))
}

/** Common requests. */
object RestRequest {

  /** A request with a JSON body. */
  def json(method: String, path: String, body: Json): RestRequest = RestRequest(method, path, body = Some(RestBody.Document(body)))
}
