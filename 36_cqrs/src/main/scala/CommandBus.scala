package dev.coilix.cqrs

import dev.coilix.common.EitherIO

/**
 * Runs a command on the [[dev.coilix.cqrs.CommandLine]] of the base type of its states; the one entry of commands from code,
 * GraphQL, messages and schedules.
 *
 * ```scala
 * for {
 *   origin <- EitherT.liftF(CommandOrigin.of(None, CommandSource.Code))
 *   placed <- bus.send(PlaceOrder(cart), origin)
 * } yield placed.change.after
 * ```
 *
 * A command without a line fails the `IO` with a [[dev.coilix.cqrs.MissingCommandLineException]], which the startup check of
 * [[dev.coilix.cqrs.Commands]] prevents for registered commands.
 */
trait CommandBus {

  /** Runs `command` with the retries of the command or, without them, of `coilix.cqrs.conflict-retry`. */
  def send[K, B, S <: B, O[+X] <: Outcome[X], E, RCtx](
    command: CqrsCommand[K, B, S, O, E, RCtx],
    origin:  CommandOrigin
  ): EitherIO[E, Processed[K, S, O[S]]]

  /** Runs `command` with the retries of the command or, without them, with `retry`. */
  def send[K, B, S <: B, O[+X] <: Outcome[X], E, RCtx](
    command: CqrsCommand[K, B, S, O, E, RCtx],
    origin:  CommandOrigin,
    retry:   ConflictRetry
  ): EitherIO[E, Processed[K, S, O[S]]]
}
