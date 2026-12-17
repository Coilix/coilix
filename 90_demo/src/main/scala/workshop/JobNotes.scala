package dev.coilix.demo
package workshop

import dev.coilix.graphql.InputObject
import dev.coilix.graphql.OutputObject

/**
 * Notes attached to a service job, written and read as JSON by the service board and as GraphQL by
 * [[dev.coilix.demo.workshop.ServiceJobsGraph]].
 *
 * @param handover
 *   the note read out when the vehicle is handed over
 * @param internal
 *   the note for the workshop staff
 */
final case class JobNotes(handover: Option[String], internal: Option[String]) derives InputObject, OutputObject

/** The notes of a new job. */
object JobNotes {

  /** A job without notes. */
  val empty: JobNotes = JobNotes(None, None)
}
