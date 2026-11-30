package dev.coilix.demo
package workshop

import cats.effect.IO
import cats.effect.Ref
import dev.coilix.annotation.EventListener
import dev.coilix.annotation.Slf4s
import dev.coilix.processing.ProcessorEvent
import dev.coilix.processing.WorkerState

/**
 * Watches the background processors of the workshop through their `ProcessorEvent`s: logs every failure of a shard and keeps
 * the latest state of each shard for the workshop screen.
 *
 * @param states
 *   the latest state of each shard, such as `fault-code-export#1`
 */
@Slf4s
case class ProcessorWatch(states: Ref[IO, Map[String, WorkerState]]) {

  /** The latest state of each shard that changed its state. */
  def latest: IO[Map[String, WorkerState]] = states.get

  /** Keeps the new state of the shard. */
  @EventListener
  def changed(event: ProcessorEvent.ShardStateChanged): IO[Unit] =
    states.update(_.updated(s"${event.processor.name}#${event.shard}", event.to))

  /** Logs the failure of a shard. */
  @EventListener
  def failed(event: ProcessorEvent.ShardFailed): IO[Unit] =
    logF.warn(s"Shard ${event.processor.name}#${event.shard} failed: ${event.failure.message}")
}
