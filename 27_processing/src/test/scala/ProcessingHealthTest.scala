package dev.coilix.processing

import dev.coilix.diagnostics.HealthStatus
import java.time.Instant
import munit.FunSuite

final class ProcessingHealthTest extends FunSuite {

  private val now = Instant.parse("2026-12-01T10:00:00Z")

  private val failure = FailureInfo(FailureStage.Process, "java.lang.IllegalStateException", "offline", "", now)

  private def shard(index: Int, state: WorkerState, failed: Boolean = false): (ShardKey, ShardSupervision) =
    ShardKey(TestProcessor.Ticker, index) -> ShardSupervision(state, now, lastFailure = Option.when(failed)(failure))

  test("is up when every shard runs, completed or stopped") {
    val health =
      ProcessingHealth.of(List(shard(0, WorkerState.Running), shard(1, WorkerState.Completed), shard(2, WorkerState.Stopped)))
    assertEquals(health, ProcessingHealth.up)
  }

  test("is degraded by a paused shard or one waiting to restart") {
    val health = ProcessingHealth.of(List(shard(0, WorkerState.Paused), shard(1, WorkerState.Backoff, failed = true)))
    assertEquals(health, ProcessingHealth(HealthStatus.Degraded, List("ticker#0 is Paused", "ticker#1 waits to restart: offline")))
  }

  test("is down when a shard failed, with every reason") {
    val health = ProcessingHealth.of(List(shard(0, WorkerState.Paused), shard(1, WorkerState.Failed, failed = true)))
    assertEquals(health.status, HealthStatus.Down)
    assertEquals(health.state.reason, "ticker#0 is Paused; ticker#1 is Failed: offline")
  }
}
