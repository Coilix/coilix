package dev.coilix.processing
package reckless

import cats.effect.IO
import dev.coilix.processing.annotation.Processor
import fs2.Stream

/** Drops elements whose acknowledgement failed, which is a startup error. */
@Processor
final class Reckless extends StatelessProcessor[String] {

  override val id: TestProcessor = TestProcessor.Reckless

  override def source(shard: Shard): Stream[IO, String] = Stream.empty

  override def process(element: String, context: ElementContext): IO[Unit] = IO.unit

  override def failures: FailureHandling = FailureHandling.at(FailureStage.Acknowledge)(FailureDecision.Skip)
}
