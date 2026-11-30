package dev.coilix.demo
package workshop

import cats.effect.IO
import cats.effect.Ref
import dev.coilix.annotation.Slf4s
import dev.coilix.common.ServiceLifecycle

/**
 * The diagnostic tester of the bays, connected while the workshop is open.
 *
 * It extends [[dev.coilix.common.ServiceLifecycle]] instead of annotating methods: Coilix runs `start` once the
 * [[dev.coilix.demo.workshop.WorkshopConfiguration]] has made the station in `IO`, and `stop` when the workshop closes.
 *
 * @param connected
 *   whether the tester is connected
 */
@Slf4s
case class DiagnosticStation(connected: Ref[IO, Boolean]) extends ServiceLifecycle {

  /** Whether the tester is connected. */
  def isConnected: IO[Boolean] = connected.get

  /** Connects the tester. */
  override def start: IO[Unit] = connected.set(true) *> logF.info("Diagnostic tester connected")

  /** Disconnects the tester. */
  override def stop: IO[Unit] = connected.set(false) *> logF.info("Diagnostic tester disconnected")
}
