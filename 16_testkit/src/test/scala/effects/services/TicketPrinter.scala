package dev.coilix.testkit
package effects
package services

import cats.effect.IO
import dev.coilix.annotation.Component
import dev.coilix.annotation.PostConstruct
import dev.coilix.common.ServiceLifecycle

@Component
final class TicketPrinter(journal: ServiceJournal) extends ServiceLifecycle {

  @PostConstruct
  def loadPaper(): IO[Unit] = IO(journal.record("paper loaded"))

  override def start: IO[Unit] = IO(journal.record("printer started"))

  override def stop: IO[Unit] = IO(journal.record("printer stopped"))
}
