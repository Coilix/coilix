package dev.coilix.demo
package workshop

import dev.coilix.processing.ProcessorId

/** The background processors of the workshop. */
sealed trait WorkshopProcessor extends ProcessorId

/** The identifiers of the background processors of the workshop. */
object WorkshopProcessor {

  /** Exports the fault codes of the fleet, configured under `coilix.processors.fault-code-export`. */
  case object FaultCodeExport extends WorkshopProcessor

  /** Checks in the vehicles of the fleet as a stream, configured under `coilix.processors.vehicle-check-in`. */
  case object VehicleCheckIn extends WorkshopProcessor

  /**
   * Reads the announced check-ins from Kafka for the parts desk, configured under `coilix.processors.parts-desk-intake` and
   * disabled unless the demo runs with Kafka.
   */
  case object PartsDeskIntake extends WorkshopProcessor

  /** Reviews the warranty claims of the fleet one by one, configured under `coilix.processors.warranty-claim-review`. */
  case object WarrantyClaimReview extends WorkshopProcessor

  /** Uploads the fleet to the registry of the manufacturer in batches, configured under `coilix.processors.fleet-registry-upload`. */
  case object FleetRegistryUpload extends WorkshopProcessor

  /** Collects the fault codes of each vehicle into a summary, configured under `coilix.processors.fault-tally`. */
  case object FaultTally extends WorkshopProcessor
}
