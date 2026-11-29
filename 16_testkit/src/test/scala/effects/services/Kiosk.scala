package dev.coilix.testkit
package effects
package services

import cats.effect.IO
import dev.coilix.common.ServiceLifecycle

final case class Kiosk(journal: ServiceJournal) extends ServiceLifecycle {

  override def start: IO[Unit] = IO(journal.record("kiosk started"))

  override def stop: IO[Unit] = IO(journal.record("kiosk stopped"))
}
