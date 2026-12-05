package dev.coilix.cqrs
package shop

import cats.effect.IO
import cats.effect.Ref
import dev.coilix.security.Principal
import scala.concurrent.duration.DurationInt

case class TestShop(
  store:   ShopStore,
  journal: Ref[IO, List[String]],
  line:    DefaultCommandLine[String, Record, ShopOutcome, CommandFailure, ShopWriter, ShopReader]
) {
  val bus: CommandBus = DefaultCommandBus(List(line), CqrsSettings(ConflictRetry(maxTime = 5.seconds)), CqrsInstruments.noop)

  def send[S <: Record](
    command:   CqrsCommand[String, Record, S, ShopOutcome, CommandFailure, ShopReader],
    principal: Option[String] = None
  ): IO[Either[CommandFailure, Processed[String, S, ShopOutcome[S]]]] =
    origin(principal).flatMap(bus.send(command, _).value)

  def sendWith[S <: Record](
    command: CqrsCommand[String, Record, S, ShopOutcome, CommandFailure, ShopReader],
    retry:   ConflictRetry
  ): IO[Either[CommandFailure, Processed[String, S, ShopOutcome[S]]]] =
    origin(None).flatMap(bus.send(command, _, retry).value)

  private def origin(principal: Option[String]): IO[CommandOrigin] =
    CommandOrigin.of(principal.map(id => Principal(id, id)), CommandSource.Code)
}

object TestShop {
  def create: IO[TestShop] =
    for {
      store   <- ShopStore.create
      journal <- Ref.of[IO, List[String]](Nil)
    } yield TestShop(store, journal, lineOf(store, journal))

  def lineOf(
    store:   ShopStore,
    journal: Ref[IO, List[String]]
  ): DefaultCommandLine[String, Record, ShopOutcome, CommandFailure, ShopWriter, ShopReader] =
    CommandLine(store, store, ShopContexts(journal), guard = IntruderGuard(), enricher = KindNotes(), effects = JournalEffects())
}
