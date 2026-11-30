package dev.coilix.demo
package workshop

import cats.effect.IO
import dev.coilix.demo.vehicle.Vin
import dev.coilix.processing.ElementContext
import dev.coilix.processing.Shard
import dev.coilix.processing.StatefulProcessor
import dev.coilix.processing.Step
import dev.coilix.processing.annotation.Processor
import fs2.Stream

/**
 * Collects the fault codes of each vehicle of the fleet as they are read, in a state per vehicle, and posts the summary of a
 * vehicle on the [[dev.coilix.demo.workshop.FaultSummaryBoard]] when its scan is complete, removing the state.
 *
 * @param properties
 *   the fleet of the workshop
 * @param board
 *   the board that shows the summaries
 */
@Processor
case class FaultTally(properties: WorkshopProperties, board: FaultSummaryBoard)
    extends StatefulProcessor[FaultReading, Vin, List[String], FaultSummary] {

  override val id: WorkshopProcessor = WorkshopProcessor.FaultTally

  override def source(shard: Shard): Stream[IO, FaultReading] =
    Stream.emits(properties.vehicles.flatMap(scanOf))

  override def key(reading: FaultReading): Vin = reading.vin

  override def initial(vin: Vin): List[String] = Nil

  override def step(codes: List[String], reading: FaultReading, context: ElementContext): IO[Step[List[String], FaultSummary]] =
    IO.pure(reading.faultCode.fold(Step.done(List(FaultSummary(reading.vin, codes))))(code => Step.update(codes :+ code)))

  override def emit(summaries: List[FaultSummary], shard: Shard): IO[Unit] = board.post(summaries)

  override def elementId(reading: FaultReading): String = s"${reading.vin.value}/${reading.faultCode.getOrElse("end")}"

  private def scanOf(vehicle: VehicleSettings): List[FaultReading] =
    vehicle.modules.flatMap(_.faults).map(code => FaultReading(vehicle.vin, Some(code))) :+ FaultReading(vehicle.vin, None)
}
