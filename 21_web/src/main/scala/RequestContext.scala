package dev.coilix.web

import dev.coilix.security.AccessContext
import dev.coilix.security.Principal
import scala.util.Try

/**
 * What Coilix knows about a request beside its content, available to endpoints with [[dev.coilix.web.Context]].
 *
 * @param requestId
 *   the identifier of the request, from `traceparent` or `X-Request-Id` or new, also in the MDC as `requestId`, in the
 *   `X-Request-Id` header of the response and as the `errorId` of a failure
 * @param principal
 *   who makes the request, if it has valid credentials
 * @param access
 *   the values of the request for the `PermissionResolver`, the headers
 * @param languages
 *   the languages the caller accepts, best first: from `Accept-Language`, then the `locale` of the principal
 */
case class RequestContext(requestId: String, principal: Option[Principal], access: AccessContext, languages: List[String])

/** Building the context of a request. */
object RequestContext {

  /** The context of the request with its identifier and principal. */
  def of(requestId: String, principal: Option[Principal], request: HttpRequest): RequestContext =
    RequestContext(
      requestId,
      principal,
      AccessContext(request.headers),
      (accepted(request) ++ principal.flatMap(_.locale)).distinct
    )

  private def accepted(request: HttpRequest): List[String] =
    request
      .header("accept-language")
      .toList
      .flatMap(_.split(',').toList)
      .flatMap(weighted)
      .sortBy(-_._2)
      .map(_._1)

  private def weighted(range: String): Option[(String, Double)] =
    range.split(';').toList.map(_.trim) match {
      case tag :: parameters if tag.nonEmpty && tag != "*" => Some(tag -> parameters.collectFirst(qualityOf).flatten.getOrElse(1.0))
      case _                                               => None
    }

  private val qualityOf: PartialFunction[String, Option[Double]] = {
    case parameter if parameter.startsWith("q=") => Try(parameter.drop(2).toDouble).toOption
  }
}
