package dev.coilix.demo
package workshop

import dev.coilix.annotation.Discriminator
import dev.coilix.annotation.TypeName
import dev.coilix.json.DecoderObject

/**
 * Why work on a service job stopped, read from JSON whose field `kind` names the case, such as
 * `{"kind":"waiting-for-parts","part":"brake pads"}` or `{"kind":"customer-approval"}`.
 */
@Discriminator("kind")
sealed trait PauseCause derives DecoderObject {

  /** The cause as written to the internal note. */
  def text: String
}

/** The causes of a pause. */
object PauseCause {

  /** The job waits for `part`. */
  @TypeName("waiting-for-parts")
  final case class WaitingForParts(part: String) extends PauseCause {
    override def text: String = s"waiting for $part"
  }

  /** The job waits until the customer approves the work. */
  @TypeName(value = "customer-approval", aliases = Array("approval"))
  case object CustomerApproval extends PauseCause {
    override def text: String = "waiting for the customer"
  }
}
