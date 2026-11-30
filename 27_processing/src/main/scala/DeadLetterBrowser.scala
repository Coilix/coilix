package dev.coilix.processing

import cats.effect.IO

/** Reading and removing dead letters, offered by queues that keep them, such as [[dev.coilix.processing.InMemoryDeadLetterQueue]]. */
trait DeadLetterBrowser {

  /** The latest entries of the processor, newest first, at most `limit`. */
  def list(processor: ProcessorId, limit: Int): IO[List[DeadLetterEntry[Any]]]

  /** Removes the entries of the processor with the given element identifiers. */
  def discard(processor: ProcessorId, elementIds: List[String]): IO[Unit]
}
