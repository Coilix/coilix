package dev.coilix.processing

import cats.effect.IO
import cats.effect.Ref
import dev.coilix.annotation.Slf4s

/**
 * The default [[dev.coilix.processing.DeadLetterQueue]]: it logs every entry and keeps the latest `capacity` entries of all
 * processors in memory, dropping the oldest, so they can be read through [[dev.coilix.processing.DeadLetterBrowser]] until the
 * application stops. The capacity is set with `coilix.processors.dead-letter-capacity`, 1000 by default.
 */
@Slf4s
case class InMemoryDeadLetterQueue(entries: Ref[IO, Vector[DeadLetterEntry[Any]]], capacity: Int)
    extends DeadLetterQueue
    with DeadLetterBrowser {

  override def publish(entry: DeadLetterEntry[Any]): IO[Unit] =
    logF.warn(described(entry)) *> entries.update(current => (current :+ entry).takeRight(capacity))

  override def list(processor: ProcessorId, limit: Int): IO[List[DeadLetterEntry[Any]]] =
    entries.get.map(_.reverseIterator.filter(_.processor == processor).take(limit).toList)

  override def discard(processor: ProcessorId, elementIds: List[String]): IO[Unit] =
    entries.update(_.filterNot(entry => entry.processor == processor && elementIds.contains(entry.elementId)))

  private def described(entry: DeadLetterEntry[Any]): String =
    List(
      s"Element ${entry.elementId} of shard ${entry.processor.name}#${entry.shard} went to dead letters after",
      s"${entry.failure.errorClass}: ${entry.failure.message} at stage ${entry.failure.stage}"
    ).mkString(" ")
}

/** Creates in-memory dead letter queues. */
object InMemoryDeadLetterQueue {

  /** The number of entries kept when the configuration sets none. */
  val defaultCapacity: Int = 1000

  /** An empty queue keeping at most `capacity` entries. */
  def create(capacity: Int = defaultCapacity): IO[InMemoryDeadLetterQueue] =
    IO.raiseUnless(capacity >= 1)(IllegalArgumentException(s"capacity must be at least 1, got $capacity")) *>
      Ref.of[IO, Vector[DeadLetterEntry[Any]]](Vector.empty).map(InMemoryDeadLetterQueue(_, capacity))
}
