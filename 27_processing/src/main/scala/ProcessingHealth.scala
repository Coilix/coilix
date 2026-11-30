package dev.coilix.processing

import dev.coilix.diagnostics.HealthState
import dev.coilix.diagnostics.HealthStatus

/**
 * The health of the processors of this replica, from [[dev.coilix.processing.ProcessorManager.health]].
 *
 * `Down` means a shard is `Failed` and waits to be started through the manager, which does not make the replica dead, so it
 * belongs to readiness and alerts, not to liveness. `Degraded` means a shard waits in `Backoff` or is `Paused`.
 *
 * @param status
 *   the worst status of the shards
 * @param reasons
 *   why each shard that is not up is so, such as `invoice-export#1 is Failed: the warehouse is offline`
 */
case class ProcessingHealth(status: HealthStatus, reasons: List[String]) {

  /** The health as the state of a health indicator, with the reasons joined. */
  def state: HealthState = HealthState(status, reasons.mkString("; "))
}

/** Computing the health of shards. */
object ProcessingHealth {

  /** Every shard is up. */
  val up: ProcessingHealth = ProcessingHealth(HealthStatus.Up, Nil)

  /** The health of the shards with their supervisions. */
  private[processing] def of(shards: List[(ShardKey, ShardSupervision)]): ProcessingHealth = {
    val problems = shards.flatMap((key, supervision) => problemOf(key, supervision))
    ProcessingHealth(HealthStatus.worst(problems.map(_._1)), problems.map(_._2))
  }

  private def problemOf(key: ShardKey, supervision: ShardSupervision): Option[(HealthStatus, String)] =
    supervision.state match {
      case WorkerState.Failed  => Some(HealthStatus.Down -> s"$key is Failed${causeOf(supervision)}")
      case WorkerState.Backoff => Some(HealthStatus.Degraded -> s"$key waits to restart${causeOf(supervision)}")
      case WorkerState.Paused  => Some(HealthStatus.Degraded -> s"$key is Paused")
      case _                   => None
    }

  private def causeOf(supervision: ShardSupervision): String =
    supervision.lastFailure.fold("")(failure => s": ${failure.message}")
}
