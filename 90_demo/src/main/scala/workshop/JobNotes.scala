package dev.coilix.demo
package workshop

import dev.coilix.json.JsonObject

/**
 * Notes attached to a service job, written and read as JSON by the service board.
 *
 * @param customer
 *   the note shown to the customer
 * @param internal
 *   the note for the workshop staff
 */
final case class JobNotes(customer: Option[String], internal: Option[String]) derives JsonObject

/** The notes of a new job. */
object JobNotes {

  /** A job without notes. */
  val empty: JobNotes = JobNotes(None, None)
}
