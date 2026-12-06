package dev.coilix.web
package garage

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.annotation.Controller
import dev.coilix.common.EitherIO
import dev.coilix.security.Principal

/** The controller of the test garage: vehicle `LOCK` is locked, `LOST` is lost and others are unknown except `WVW1`. */
@Controller
final class GarageController extends GarageApi {
  override def hours(): IO[String] = IO.pure("8-18")

  override def me(technician: Technician, again: Technician): IO[String] =
    IO.pure(s"${technician.name} senior ${technician.senior} at ${technician.bay.getOrElse("no bay")} same ${technician == again}")

  override def tow(bay: Int, vin: String, technician: Technician): IO[String] =
    IO.pure(s"$vin towed from bay $bay by ${technician.name}")

  override def greeting(technician: Option[Technician]): IO[String] = IO.pure(s"hello ${technician.fold("guest")(_.name)}")

  override def bay(bay: Int, detail: Option[Boolean], tags: List[String]): IO[String] =
    IO.pure(s"bay $bay detail ${detail.getOrElse(false)} tags ${tags.mkString(",")}")

  override def find(vin: String, user: Principal): EitherIO[VehicleError, Response[String]] =
    vin match {
      case "WVW1" => EitherT.rightT(Response.ok(s"$vin for ${user.name}").withHeader("X-Vehicle", vin))
      case "LOST" => EitherT.leftT(VehicleError.Lost(vin))
      case other  => EitherT.leftT(VehicleError.Unknown(other))
    }

  override def lock(vin: String): EitherIO[VehicleError, Response[Nothing]] =
    if (vin == "LOCK") EitherT.leftT(VehicleError.Locked(vin)) else EitherT.rightT(Response.noContent)

  override def park(bay: Int, driver: String): EitherIO[BayError, Response[String]] =
    if (bay == 3) EitherT.leftT(BayError.Full(bay)) else EitherT.rightT(Response.created(s"parked by $driver"))

  override def inspect(inspection: Inspection): IO[Response[String]] = IO.pure(Response.created(inspection.note))

  override def remove(vin: String): IO[Unit] = IO.unit

  override def broken(): IO[String] = IO.raiseError(IllegalStateException("the lift is jammed"))
}
