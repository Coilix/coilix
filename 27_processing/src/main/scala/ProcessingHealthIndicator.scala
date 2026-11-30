package dev.coilix.processing

import cats.effect.IO
import dev.coilix.diagnostics.HealthIndicator
import dev.coilix.diagnostics.HealthKind
import dev.coilix.diagnostics.HealthState

/**
 * The readiness of the background processors of this replica, from [[dev.coilix.processing.ProcessorManager.health]]: not
 * ready when a shard is `Failed`, degraded when one waits in `Backoff` or is `Paused`.
 *
 * @param manager
 *   the manager of the processors
 */
case class ProcessingHealthIndicator(manager: ProcessorManager) extends HealthIndicator {

  override def name: String = "processing"

  override def kind: HealthKind = HealthKind.Readiness

  override def state: IO[HealthState] = manager.health.map(_.state)
}
