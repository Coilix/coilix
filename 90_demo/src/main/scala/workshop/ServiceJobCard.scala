package dev.coilix.demo
package workshop

import dev.coilix.config.enums.EnumResolver
import dev.coilix.config.enums.OpenEnums.reportIfOther
import dev.coilix.demo.vehicle.ModuleKind
import dev.coilix.demo.vehicle.Vin
import dev.coilix.json.EncoderObject

/**
 * A service job as the service board sends it as JSON: the [[dev.coilix.demo.vehicle.Vin]] as text, the system of the
 * vehicle by the name of its case, and the notes as an object.
 *
 * @param vin
 *   the vehicle of the job
 * @param task
 *   what the job does, written by its name, such as `brakes`
 * @param system
 *   the system of the vehicle the task works on, when the task names one
 * @param notes
 *   the notes of the job
 */
final case class ServiceJobCard(vin: Vin, task: ServiceTask, system: Option[ModuleKind], notes: JobNotes)
    derives EncoderObject

/** Cards of the jobs of the ledger. */
object ServiceJobCard {

  /**
   * The card of a job of the ledger, such as `WVWZZZ1KZ6W000001 brakes`: its vehicle and task. A task without its own case,
   * such as `wheel-alignment`, is reported as an unrecognized value, so the log and the metrics show that the board uses it.
   */
  def apply(job: String, notes: JobNotes): ServiceJobCard = {
    val (vin, task) = job.span(_ != ' ')
    val name        = task.trim
    ServiceJobCard(
      Vin(vin),
      EnumResolver.valueOf[ServiceTask](name).reportIfOther,
      ModuleKind.values.find(_.toString.equalsIgnoreCase(name)),
      notes
    )
  }
}
