package dev.coilix.demo
package workshop

import dev.coilix.annotation.Discriminator
import dev.coilix.json.DecoderObject

/**
 * Something that happened to a service job, which the service board reads from a JSON body whose field `type` gives its
 * [[dev.coilix.demo.workshop.JobEventKind]], such as `{"type":"parts-ordered","part":"brake pads"}` or
 * `{"type":"resumed"}`, and writes to the internal note of the job.
 */
sealed trait JobEvent derives DecoderObject {

  /** What happened, written as the field `type`. */
  @Discriminator("type") def kind: JobEventKind

  /** The line written to the internal note after the kind. */
  def detail: String

  /** The line written to the internal note. */
  def line: String =
    if (detail.isEmpty) kind.toString else s"$kind: $detail"
}

/** The events of a job. */
object JobEvent {

  /** A part was ordered for the job. */
  final case class PartsOrdered(part: String) extends JobEvent {
    override val kind: JobEventKind.PartsOrdered.type = JobEventKind.PartsOrdered

    override def detail: String = part
  }

  /** Work on the job stopped because of `cause`. */
  final case class Paused(cause: PauseCause) extends JobEvent {
    override val kind: JobEventKind.Paused.type = JobEventKind.Paused

    override def detail: String = cause.text
  }

  /** Work on the job goes on. */
  case object Resumed extends JobEvent {
    override val kind: JobEventKind.Resumed.type = JobEventKind.Resumed

    override def detail: String = ""
  }
}
