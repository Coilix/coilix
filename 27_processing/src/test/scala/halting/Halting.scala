package dev.coilix.processing
package halting

import cats.effect.IO
import dev.coilix.processing.annotation.Processor
import fs2.Stream

/** Stops its shard on the first failure. */
@Processor
final class Halting(journal: Journal) extends StatelessProcessor[String] {

  override val id: TestProcessor = TestProcessor.Halting

  override def source(shard: Shard): Stream[IO, String] = Stream("broken")

  override def process(element: String, context: ElementContext): IO[Unit] =
    IO(journal.add(s"attempt $element")) *> IO.raiseError(IllegalStateException(s"$element is broken"))

  override def failures: FailureHandling = FailureHandling.otherwise(FailureDecision.Stop)
}
