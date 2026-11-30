package dev.coilix.processing
package poison

import cats.effect.IO
import dev.coilix.processing.annotation.Processor
import fs2.Stream

/** Books payments, failing on every delivery of `bad`, which goes to dead letters on its second delivery. */
@Processor
final class Booking(journal: Journal) extends StatelessProcessor[String] {

  override val id: TestProcessor = TestProcessor.Booking

  override def source(shard: Shard): Stream[IO, String] = Stream("good", "bad", "late")

  override def process(element: String, context: ElementContext): IO[Unit] =
    IO(journal.add(s"book $element ${context.delivery}")) *>
      IO.raiseWhen(element == "bad")(IllegalArgumentException(s"cannot book $element"))

  override def failures: FailureHandling = FailureHandling.poisonAfter(2)(FailureDecision.DeadLetter)
}
