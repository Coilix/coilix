package dev.coilix.demo
package repairs

import cats.effect.IO
import dev.coilix.annotation.Bean
import dev.coilix.annotation.Configuration
import dev.coilix.context.Provider
import dev.coilix.cqrs.CommandBus
import dev.coilix.cqrs.CommandContextFactory
import dev.coilix.cqrs.CommandContexts
import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.CommandLine

/** The command line of the records of the workshop with its stations. */
@Configuration
final class RepairConfiguration {

  /** The records of the workshop. */
  @Bean
  def repairStore: IO[RepairStore] = RepairStore.create

  /** The board of what happened. */
  @Bean
  def repairBoard: IO[RepairBoard] = RepairBoard.create

  /** The command line of the records of the workshop. */
  @Bean
  def repairLine(
    store:    RepairStore,
    board:    RepairBoard,
    bus:      Provider[CommandBus]
  ): CommandLine[String, WorkshopRecord, RepairOutcome, CommandFailure, RepairDispatch, RepairReader] =
    CommandLine(
      store,
      store,
      CommandContextFactory.pure(origin => CommandContexts(RepairDispatch(origin), RepairReader(origin.principal))),
      guard    = CustomerGuard(),
      enricher = InvoiceOnClose(),
      effects  = RepairEffects(board, bus)
    )
}
