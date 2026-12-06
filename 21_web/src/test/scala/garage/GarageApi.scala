package dev.coilix.web
package garage

import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.security.Principal
import dev.coilix.security.Public
import dev.coilix.security.Requires
import dev.coilix.security.RolesAllowed

/** The endpoints of the test garage, with every return form, parameter source and access annotation. */
@HttpApi("/garage")
@RolesAllowed(GarageRole.Mechanic)
@ErrorConverter[VehicleErrors]
trait GarageApi derives HttpEndpoints {
  @Get("/hours")
  @Public
  def hours(): IO[String]

  @Get("/bays/{bay}")
  @Public
  def bay(@Path bay: Int, @Query detail: Option[Boolean], @Query("tag") tags: List[String]): IO[String]

  @Get("/vehicles/{vin}")
  def find(@Path vin: String, @Context user: Principal): EitherIO[VehicleError, Response[String]]

  @Put("/vehicles/{vin}/lock")
  @ErrorConverter[StrictErrors]
  def lock(@Path vin: String): EitherIO[VehicleError, Response[Nothing]]

  @Post("/bays/{bay}/vehicles")
  def park(@Path bay: Int, @Header("X-Driver") driver: String): EitherIO[BayError, Response[String]]

  @Post("/inspections")
  def inspect(@Body @Valid inspection: Inspection): IO[Response[String]]

  @Delete("/vehicles/{vin}")
  @Requires(Vehicles.Remove)
  def remove(@Path vin: String): IO[Unit]

  @Get("/me")
  def me(@Context technician: Technician, @Context again: Technician): IO[String]

  @Delete("/bays/{bay}/vehicles/{vin}")
  @Requires(Vehicles.Remove)
  def tow(@Path bay: Int, @Path vin: String, @Context technician: Technician): IO[String]

  @Get("/greeting")
  @Public
  def greeting(@Context technician: Option[Technician]): IO[String]

  @Get("/broken")
  @Public
  def broken(): IO[String]
}
