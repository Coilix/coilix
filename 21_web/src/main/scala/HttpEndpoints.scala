package dev.coilix.web

import dev.coilix.common.EitherIO

/**
 * The endpoints of an [[dev.coilix.web.HttpApi]] trait, derived at compile time, so a missing decoder, reader or writer, a
 * path variable without a parameter, a repeated route and an error type without a way to answer it stop the compilation:
 *
 * ```scala
 * @HttpApi("/vehicles")
 * trait VehicleApi derives HttpEndpoints {
 *   @Get("/{vin}")
 *   def find(@Path vin: String): EitherIO[VehicleError, Response[Vehicle]]
 * }
 * ```
 *
 * A method returns `EitherIO[E, Response[A]]`, `IO[Response[A]]`, `IO[A]` (`200`) or `IO[Unit]` (`204`).
 *
 * @tparam T
 *   the trait
 */
trait HttpEndpoints[T] {

  /** The endpoints served by the controller. */
  def endpoints(controller: T): List[Endpoint[?]]
}

/** Deriving endpoints. */
object HttpEndpoints {

  /** The endpoints of the trait `T`, read from its annotations. */
  inline def derived[T]: HttpEndpoints[T] = ${ HttpEndpointsMacro.derive[T] }
}
