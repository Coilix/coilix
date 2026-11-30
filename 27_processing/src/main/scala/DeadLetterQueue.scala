package dev.coilix.processing

import cats.effect.IO

/**
 * Where elements sent to dead letters go, one bean for all processors.
 *
 * The `processing` module provides [[dev.coilix.processing.InMemoryDeadLetterQueue]]; an application replaces it with its own
 * bean of this type, for example one writing to a Kafka topic or a database table. A failed publication restarts the worker,
 * so the element comes back instead of being lost:
 *
 * ```scala
 * @Component
 * final class DeadLetterTable(database: Database) extends DeadLetterQueue {
 *   override def publish(entry: DeadLetterEntry[Any]): IO[Unit] = database.insertDeadLetter(entry)
 * }
 * ```
 */
trait DeadLetterQueue {

  /** Stores the entry. */
  def publish(entry: DeadLetterEntry[Any]): IO[Unit]
}
