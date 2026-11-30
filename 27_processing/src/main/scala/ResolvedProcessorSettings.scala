package dev.coilix.processing

import scala.concurrent.duration.FiniteDuration

/**
 * The effective settings of one processor, after the configuration, the code and the defaults of Coilix.
 *
 * @param shardCount
 *   the number of shards
 * @param slotCount
 *   the number of slots
 * @param assignment
 *   how shards are assigned to replicas
 * @param enabled
 *   whether the processor starts with the application
 * @param policy
 *   how its shards are supervised
 * @param drainTimeout
 *   how long the work of a shard may run after the stop signal before it is cancelled; without it half of the stop timeout
 * @param failures
 *   the failure handling of a [[dev.coilix.processing.StatelessProcessor]] with the parts its configuration replaces
 */
final case class ResolvedProcessorSettings(
  shardCount:   Int,
  slotCount:    Int,
  assignment:   ShardAssignment,
  enabled:      Boolean,
  policy:       SupervisionPolicy,
  drainTimeout: Option[FiniteDuration]  = None,
  failures:     Option[FailureHandling] = None
)
