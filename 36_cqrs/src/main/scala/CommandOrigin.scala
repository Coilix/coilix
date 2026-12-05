package dev.coilix.cqrs

import cats.effect.IO
import cats.effect.std.UUIDGen
import dev.coilix.security.Principal

/**
 * Who runs a command, from where, and as a result of what; the [[dev.coilix.cqrs.CommandContextFactory]] builds the contexts
 * of the application from it.
 *
 * Each run of a command has its own origin. A follow-up command keeps the correlation of the command that sent it and names
 * that command as its cause, so that the chain of changes can be followed in logs:
 *
 * ```scala
 * for {
 *   origin <- CommandOrigin.of(Some(principal), CommandSource.GraphQL)
 *   placed <- bus.send(PlaceOrder(cart), origin).value
 *   next   <- origin.followUp
 *   _      <- bus.send(ReserveStock(cart), next).value
 * } yield placed
 * ```
 *
 * @param commandId
 *   the identifier of this run
 * @param principal
 *   who runs the command, `None` for the system itself
 * @param source
 *   where the command came from
 * @param correlationId
 *   the identifier shared by a command and all commands that follow from it
 * @param causationId
 *   the identifier of the command that sent this one
 */
case class CommandOrigin(
  commandId:     String,
  principal:     Option[Principal],
  source:        CommandSource,
  correlationId: String,
  causationId:   Option[String]
) {

  /** The origin of a command sent by the effects of this one, by the same principal. */
  def followUp: IO[CommandOrigin] =
    CommandOrigin.newId.map(id => copy(commandId = id, source = CommandSource.FollowUp, causationId = Some(commandId)))
}

/** Creates origins. */
object CommandOrigin {

  /** The origin of a command that starts a new chain, which is its own correlation. */
  def of(principal: Option[Principal], source: CommandSource): IO[CommandOrigin] =
    newId.map(id => CommandOrigin(id, principal, source, id, None))

  private def newId: IO[String] = UUIDGen[IO].randomUUID.map(_.toString)
}
