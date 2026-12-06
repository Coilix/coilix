package dev.coilix.web

import cats.effect.IO
import dev.coilix.common.TypeInfo
import dev.coilix.security.AccessRule

/**
 * One HTTP endpoint of a controller, made by [[dev.coilix.web.HttpEndpoints]].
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
 * @param handle
 *   answers a call that passed the access rule
 * @param beans
 *   the beans the endpoint looks up, which the startup requires
 */
case class Endpoint(
  api:      String,
  name:     String,
  method:   HttpMethod,
  template: PathTemplate,
  rule:     AccessRule,
  handle: EndpointCall => IO[HttpResponse],
  beans:    List[TypeInfo[?]] = Nil
) {

  /** The endpoint as `GET /vehicles/{vin}`, for logs. */
  def route: String = s"${method.name} $template"
}
