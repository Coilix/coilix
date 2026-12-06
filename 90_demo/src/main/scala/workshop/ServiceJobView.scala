package dev.coilix.demo
package workshop

import dev.coilix.demo.vehicle.Vin
import dev.coilix.graphql.ContextObject
import sangria.macros.derive.AddFields
import sangria.schema.Field
import sangria.schema.IntType

/**
 * An open service job as the GraphQL queries of [[dev.coilix.demo.workshop.ServiceJobsGraph]] return it: the
 * [[dev.coilix.demo.vehicle.Vin]] as its scalar, the task as written in the ledger, the notes as an object and
 * `sameVehicle`, the number of the other open jobs of its vehicle, read from the [[dev.coilix.demo.workshop.ServiceShift]].
 *
 * @param vin
 *   the vehicle of the job
 * @param task
 *   what the job does, such as `brakes`
 * @param notes
 *   the notes of the job
 */
final case class ServiceJobView(vin: Vin, task: String, notes: JobNotes)

/** Views of the jobs of the ledger and their GraphQL type. */
object ServiceJobView extends ShiftObject[ServiceJobView] {

  /** The fields of the view and `sameVehicle`, counted in the jobs of the shift. */
  override lazy val objectType = ContextObject.derived(
    AddFields(
      Field(
        "sameVehicle",
        IntType,
        resolve = context => context.ctx.jobs.count(job => job.vin == context.value.vin && job != context.value)
      )
    )
  )

  /** The view of a job of the ledger, such as `WVWZZZ1KZ6W000001 brakes`. */
  def apply(job: String, notes: JobNotes): ServiceJobView = {
    val (vin, task) = job.span(_ != ' ')
    ServiceJobView(Vin(vin), task.trim, notes)
  }
}
