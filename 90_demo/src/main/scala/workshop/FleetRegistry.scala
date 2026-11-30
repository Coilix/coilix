package dev.coilix.demo
package workshop

import cats.effect.IO
import cats.effect.Ref
import dev.coilix.demo.vehicle.Vin

/**
 * The registry of the manufacturer that takes the vehicles of the fleet in bulk uploads.
 *
 * @param uploads
 *   the uploaded batches, in order
 */
case class FleetRegistry(uploads: Ref[IO, List[List[Vin]]]) {

  /** Uploads the vehicles in one request. */
  def upload(vins: List[Vin]): IO[Unit] = uploads.update(_ :+ vins)

  /** The uploaded batches, in order. */
  def batches: IO[List[List[Vin]]] = uploads.get
}
