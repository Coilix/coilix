package dev.coilix.web
package garage

import dev.coilix.common.validation.Validator
import dev.coilix.common.validation.Violation

/** An inspection note sent as text, which must not be empty. */
case class Inspection(note: String)

object Inspection {
  given BodyReader[Inspection] = BodyReader.text.read(_).map(Inspection(_))

  given Validator[Inspection] = Validator[Inspection].test(_.note.trim.nonEmpty)(Violation("note is empty").withPath("note"))
}
