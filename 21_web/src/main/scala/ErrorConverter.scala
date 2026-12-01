package dev.coilix.web

import scala.annotation.StaticAnnotation

/**
 * Names the [[dev.coilix.web.HttpErrorConverter]] bean that turns the errors of an endpoint, or of every endpoint of a trait,
 * into problems; one on a method is asked before one on its trait. The converter must handle the error type of the method,
 * or the trait does not compile:
 *
 * ```scala
 * @Get("/{vin}")
 * @ErrorConverter[VehicleErrors]
 * def find(@Path vin: String): EitherT[IO, VehicleError, Response[Vehicle]]
 * ```
 *
 * @tparam C
 *   the class of the converter bean
 */
final class ErrorConverter[C] extends StaticAnnotation
