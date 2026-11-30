package dev.coilix.processing
package crowded

import cats.effect.IO
import dev.coilix.processing.annotation.Processor
import fs2.Stream

/** Processes no element at a time, which is a startup error. */
@Processor
final class Crowded extends StatelessProcessor[String] {

  override val id: TestProcessor = TestProcessor.Crowded

  override def source(shard: Shard): Stream[IO, String] = Stream.empty

  override def process(element: String, context: ElementContext): IO[Unit] = IO.unit

  override def concurrency: Concurrency[String] = Concurrency.parallel(0)
}
