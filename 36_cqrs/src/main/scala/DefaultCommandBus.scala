package dev.coilix.cqrs

import cats.data.EitherT
import cats.effect.IO
import cats.effect.OutcomeIO
import cats.effect.kernel.Outcome.Succeeded
import dev.coilix.common.EitherIO
import dev.coilix.common.i18n.Message
import scala.concurrent.duration.FiniteDuration

/**
 * The command bus of the context: it finds the line by the class of the base type of the states of the command and records
 * the run in the [[dev.coilix.cqrs.CqrsInstruments]].
 *
 * @param lines
 *   the command lines of the context
 * @param settings
 *   the default retries after a conflict
 */
case class DefaultCommandBus(lines: List[AnyCommandLine], settings: CqrsSettings, instruments: CqrsInstruments)
    extends CommandBus {

  override def send[K, B, S <: B, O[+X] <: Outcome[X], E, RCtx](
    command: CqrsCommand[K, B, S, O, E, RCtx],
    origin:  CommandOrigin
  ): EitherIO[E, Processed[K, S, O[S]]] =
    run(command, origin, command.conflictRetry.getOrElse(settings.conflictRetry))

  override def send[K, B, S <: B, O[+X] <: Outcome[X], E, RCtx](
    command: CqrsCommand[K, B, S, O, E, RCtx],
    origin:  CommandOrigin,
    retry:   ConflictRetry
  ): EitherIO[E, Processed[K, S, O[S]]] =
    run(command, origin, command.conflictRetry.getOrElse(retry))

  private def run[K, B, S <: B, O[+X] <: Outcome[X], E, RCtx](
    command: CqrsCommand[K, B, S, O, E, RCtx],
    origin:  CommandOrigin,
    retry:   ConflictRetry
  ): EitherIO[E, Processed[K, S, O[S]]] =
    EitherT(
      IO.monotonic.flatMap(started =>
        lineOf[K, B, O, E, RCtx](command)
          .flatMap(line => line.run(command, origin, retry, instruments).value)
          .guaranteeCase(outcome => recorded(command, started, resultOf(outcome)))
      )
    )

  private def lineOf[K, B, O[+X] <: Outcome[X], E, RCtx](command: AnyCommand): IO[CommandLine[K, B, O, E, ?, RCtx]] =
    lines.filter(_.stateBase == command.stateBase) match {
      case List(line) => IO.pure(typed[K, B, O, E, RCtx](line))
      case Nil        => IO.raiseError(missing(CqrsMessages.missingLine(MissingLine(command.commandName, baseName(command)))))
      case _          => IO.raiseError(missing(CqrsMessages.ambiguousLine(AmbiguousLine(command.commandName, baseName(command)))))
    }

  /**
   * The line as the line of the command. Lines are told apart only by the class of the base type of their states, and the
   * application fixes the key, outcome, error and context types of a base type once in its own base classes, so the line
   * found for the base class of a command has the types of the command.
   */
  @SuppressWarnings(Array("org.wartremover.warts.AsInstanceOf"))
  private def typed[K, B, O[+X] <: Outcome[X], E, RCtx](line: AnyCommandLine): CommandLine[K, B, O, E, ?, RCtx] =
    line.asInstanceOf[CommandLine[K, B, O, E, ?, RCtx]]

  private def missing(problem: Message): MissingCommandLineException =
    MissingCommandLineException(problem)

  private def baseName(command: AnyCommand): String = command.stateBase.getName

  private def resultOf[E, A](outcome: OutcomeIO[Either[E, A]]): IO[String] =
    outcome match {
      case Succeeded(result) => result.map(_.fold(_ => "rejected", _ => "ok"))
      case _                 => IO.pure("failed")
    }

  private def recorded(command: AnyCommand, started: FiniteDuration, result: IO[String]): IO[Unit] =
    for {
      tag   <- result
      ended <- IO.monotonic
      tags   = List("command" -> command.commandName, "result" -> tag)
      _     <- instruments.commands.increment(tags*)
      _     <- instruments.duration.recordDuration(ended - started, tags*)
    } yield ()
}
