package dev.coilix.processing

import cats.effect.IO
import fs2.Stream

/**
 * A processor whose source gives elements that Coilix tracks one by one: it counts their deliveries, handles their failures
 * with [[dev.coilix.processing.ElementProcessor.failures]] and acknowledges them in the order of the source. It is extended by
 * [[dev.coilix.processing.StatelessProcessor]], which processes single elements, and [[dev.coilix.processing.BatchProcessor]],
 * which processes batches.
 *
 * @tparam A
 *   the type of the elements
 */
trait ElementProcessor[A] extends ProcessorDefinition {

  /** The elements of the shard, read until the source ends or the shard stops. */
  def source(shard: Shard): Stream[IO, A]

  /**
   * A stable identifier of the element, which counts its deliveries for
   * [[dev.coilix.processing.FailureHandling.poisonAfter]] and names it in logs and dead letters. The text of the element by
   * default; override it for large elements or ones with secrets, for example with the topic, partition and offset of a record.
   */
  def elementId(element: A): String = element.toString

  /** How failures are handled, [[dev.coilix.processing.FailureHandling.default]] by default. */
  def failures: FailureHandling = FailureHandling.default

  /** The reasons why the settings in the code of this processor are invalid, empty when they are valid. */
  def problems: List[String] = Nil
}
