package dev.coilix.web

import cats.effect.IO
import cats.effect.Ref
import dev.coilix.diagnostics.HealthIndicator
import dev.coilix.diagnostics.HealthKind
import dev.coilix.diagnostics.HealthState

/**
 * The readiness of the web server: down once the context starts closing, so a load balancer stops sending requests before
 * the server stops taking them.
 *
 * @param stopping
 *   whether the server is stopping
 */
case class WebReadiness(stopping: Ref[IO, Boolean]) extends HealthIndicator {

  override def name: String = "web"

  override def kind: HealthKind = HealthKind.Readiness

  override def state: IO[HealthState] = stopping.get.map(if (_) HealthState.down("the web server is stopping") else HealthState.up)

  /** Marks the server as stopping. */
  def markStopping: IO[Unit] = stopping.set(true)
}
