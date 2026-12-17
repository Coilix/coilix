package dev.coilix.elasticsearch

import io.circe.ACursor
import io.circe.Json

/**
 * A response of the REST API of Elasticsearch.
 *
 * @param body
 *   the JSON body, or `Json.Null` without one
 */
case class RestResponse(status: Int, body: Json) {

  /** Whether the status is 2xx. */
  def successful: Boolean = status >= 200 && status < 300

  /** Whether the cluster rejected the request as busy, with the status 429 or 503. */
  def busy: Boolean = status == 429 || status == 503

  /** A cursor at the root of the body. */
  def cursor: ACursor = body.hcursor

  /** The outcome of the response in the metrics. */
  def outcome: String =
    status match {
      case code if code >= 200 && code < 300 => "success"
      case 404                               => "not_found"
      case 409                               => "conflict"
      case 429 | 503                         => "rejected"
      case _                                 => "error"
    }

  /** The reason of the error in the body, such as `index_not_found_exception: no such index`. */
  def errorReason: String = {
    val error = cursor.downField("error")
    error.downField("type").as[String].toOption.zip(error.downField("reason").as[String].toOption)
      .map((kind, reason) => s"$kind: $reason")
      .orElse(error.as[String].toOption)
      .getOrElse(s"status $status")
  }
}
