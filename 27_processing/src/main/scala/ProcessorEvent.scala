package dev.coilix.processing

import java.time.Instant

/**
 * An application event about the shards of a processor on this replica, published through the `EventPublisher` of the
 * events module.
 *
 * The manager publishes the events in their order from a fiber of its own, so a slow listener never holds back the
 * processors. A listener reacts to all of them or to one case:
 *
 * ```scala
 * @Component
 * final class ProcessorAlerts(pager: Pager) {
 *   @EventListener
 *   def failed(event: ProcessorEvent.ShardFailed): IO[Unit] =
 *     pager.notify(s"${event.processor.name}#${event.shard} failed: ${event.failure.message}")
 * }
 * ```
 */
enum ProcessorEvent {

  /**
   * The worker of a shard moved from one state to another.
   *
   * @param processor
   *   the processor
   * @param shard
   *   the index of the shard
   * @param from
   *   the state before
   * @param to
   *   the state now
   * @param at
   *   when the state changed
   */
  case ShardStateChanged(processor: ProcessorId, shard: Int, from: WorkerState, to: WorkerState, at: Instant)

  /**
   * The work of a shard failed; a [[dev.coilix.processing.ProcessorEvent.ShardStateChanged]] tells whether it starts again.
   *
   * @param processor
   *   the processor
   * @param shard
   *   the index of the shard
   * @param failure
   *   the stage, the error and the time of the failure
   */
  case ShardFailed(processor: ProcessorId, shard: Int, failure: FailureInfo)
}
