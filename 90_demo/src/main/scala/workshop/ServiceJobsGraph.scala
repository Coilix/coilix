package dev.coilix.demo
package workshop

import dev.coilix.graphql.InputObject
import dev.coilix.graphql.OutputObject
import sangria.schema.Argument
import sangria.schema.Context
import sangria.schema.Field
import sangria.schema.ListType
import sangria.schema.ObjectType
import sangria.schema.Schema
import sangria.schema.StringType
import sangria.schema.fields

/**
 * The GraphQL schema of the open service jobs, whose context is the [[dev.coilix.demo.workshop.ServiceShift]]: `jobs` lists
 * them, and `preview` shows the notes of a job after a change, without saving it. The types of the schema come from the
 * handles of [[dev.coilix.demo.workshop.ServiceJobView]], [[dev.coilix.demo.workshop.JobNotes]] and
 * [[dev.coilix.demo.workshop.JobNotesChange]].
 */
object ServiceJobsGraph {

  private val job = Argument("job", StringType)

  private val change = Argument("change", summon[InputObject[JobNotesChange]].graphqlType)

  private val query = ObjectType(
    "Query",
    fields[ServiceShift, Unit](
      Field("jobs", ListType(ServiceJobView.objectType), resolve = _.ctx.jobs),
      Field(
        "preview",
        summon[OutputObject[JobNotes]].graphqlType,
        arguments                                                = List(job, change),
        resolve                                                  = context => previewed(context)
      )
    )
  )

  /** The schema with the queries `jobs` and `preview`. */
  val schema: Schema[ServiceShift, Unit] = Schema(query)

  private def previewed(context: Context[ServiceShift, Unit]): JobNotes = {
    val name: String = context.arg(job)
    val notes = context.ctx.jobs.find(view => s"${view.vin.value} ${view.task}" == name).fold(JobNotes.empty)(_.notes)
    context.arg[JobNotesChange](change).applyTo(notes)
  }
}
