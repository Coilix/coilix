package dev.coilix.web

import scala.annotation.StaticAnnotation

/**
 * Marks a trait whose methods are HTTP endpoints, with the path that prefixes theirs; the trait derives
 * [[dev.coilix.web.HttpEndpoints]], and a bean with `@Controller` that implements it serves them:
 *
 * ```scala
 * @HttpApi("/vehicles")
 * trait VehicleApi derives HttpEndpoints {
 *   @Get("/{vin}")
 *   def find(@Path vin: String): IO[Vehicle]
 * }
 * ```
 *
 * @param path
 *   the path of the endpoints, such as `/vehicles`
 */
final class HttpApi(val path: String) extends StaticAnnotation
