package dev.coilix.web

import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.common.TypeInfo
import dev.coilix.security.AccessRule
import dev.coilix.security.SecuredUser

/**
 * One HTTP endpoint of a controller, made by [[dev.coilix.web.HttpEndpoints]].
 *
 * @tparam U
 *   the type of the user on whom its access rule is decided
 *
 * @param api
 *   the simple name of the trait, such as `VehicleApi`
 * @param name
 *   the name of the method
 * @param method
 *   the HTTP method
 * @param template
 *   the path
 * @param rule
 *   what the endpoint requires, from its access annotations
 * @param subject
 *   the user of a request, on whom the access rule is decided: the user of the application the endpoint takes with
 *   `@Context`, or the principal; none without a principal
 * @param secured
 *   the user as the access policy sees it
 * @param handle
 *   answers a call that passed the access rule, with the user
 * @param beans
 *   the beans the endpoint looks up, which the startup requires
 */
case class Endpoint[U](
  api:      String,
  name:     String,
  method:   HttpMethod,
  template: PathTemplate,
  rule:     AccessRule,
  subject: (RequestContext, WebBeans) => EitherIO[HttpProblem, Option[U]],
  secured: U                          => SecuredUser,
  handle: (EndpointCall, Option[U])   => IO[HttpResponse],
  beans:    List[TypeInfo[?]] = Nil
) {

  /** The endpoint as `GET /vehicles/{vin}`, for logs. */
  def route: String = s"${method.name} $template"
}
