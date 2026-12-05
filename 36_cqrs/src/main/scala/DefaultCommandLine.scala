package dev.coilix.cqrs

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.common.EitherIO
import scala.concurrent.duration.FiniteDuration

/**
 * The command line made by [[dev.coilix.cqrs.CommandLine.apply]].
 *
 * It builds the contexts of the run, checks the violations of the command (all of them at once) and its validation, takes the
 * key, and then tries the stations from the loading to the saving: the state of another type than the command's counts as
 * missing, the change is computed again after the enrichment, and a [[dev.coilix.cqrs.ChangeKind.NoChange]] is not written.
 * A [[dev.coilix.cqrs.WriteFailure.Conflict]] starts the next try after the wait of the [[dev.coilix.cqrs.ConflictRetry]],
 * while tries and time are left, and fails with `conflict` after that. The effects run once, after the saving, and an error
 * that [[dev.coilix.cqrs.OutcomeEffects.recover]] returns becomes `effectsFailed`.
 */
case class DefaultCommandLine[K, B, O[+X] <: Outcome[X], E, Ctx, RCtx](
  loader:      StateLoader[K, B, E],
  writer:      StateWriter[K, B, O, E],
  contexts:    CommandContextFactory[Ctx, RCtx],
  guard:       AccessGuard[K, B, E, RCtx],
  enricher:    OutcomeEnricher[K, B, O, E, RCtx],
  effects:     OutcomeEffects[K, B, O, E, Ctx],
  equivalence: StateEquivalence[B],
  errors:      CommandErrors[K, E],
  stateBase:   Class[?]
) extends CommandLine[K, B, O, E, Ctx, RCtx] {

  override def run[S <: B](
    command:     CqrsCommand[K, B, S, O, E, RCtx],
    origin:      CommandOrigin,
    retry:       ConflictRetry,
    instruments: CqrsInstruments
  ): EitherIO[E, Processed[K, S, O[S]]] =
    EitherT(contexts.contexts(origin).use(context => runIn(Run(command, origin, retry, instruments), context).value))

  private def runIn[S <: B](run: Run[S], context: CommandContexts[Ctx, RCtx]): EitherIO[E, Processed[K, S, O[S]]] = {
    given RCtx = context.readOnly
    for {
      _       <- validated(run.command)
      key     <- run.command.key.run
      started <- EitherT.liftF[IO, E, FiniteDuration](IO.monotonic)
      saved   <- attempt(run, key, started, 1)
      _       <- withEffects(run, key, saved._1, saved._2)(using context.full)
    } yield Processed(run.origin.commandId, key, saved._1, saved._2)
  }

  private def validated[S <: B](command: CqrsCommand[K, B, S, O, E, RCtx])(using RCtx): EitherIO[E, Unit] =
    command.violations match {
      case Nil        => command.validate.run
      case violations => EitherT.leftT[IO, Unit](errors.invalid(violations))
    }

  private def attempt[S <: B](run: Run[S], key: K, started: FiniteDuration, attempts: Int)(using
    RCtx
  ): EitherIO[E, (Change[S], O[S])] =
    EitherT(tryOnce(run, key).value.flatMap {
      case Left(WriteFailure.Conflict)      => afterConflict(run, key, started, attempts)
      case Left(WriteFailure.Failed(error)) => IO.pure(Left(error))
      case Right(saved)                     => IO.pure(Right(saved))
    })

  private def afterConflict[S <: B](run: Run[S], key: K, started: FiniteDuration, attempts: Int)(using
    RCtx
  ): IO[Either[E, (Change[S], O[S])]] =
    run.instruments.conflicts.increment("command" -> run.command.commandName) >>
      nextDelay(run.retry, started, attempts).flatMap {
        case Some(delay) => IO.sleep(delay) >> attempt(run, key, started, attempts + 1).value
        case None        => IO.pure(Left(errors.conflict(key)))
      }

  private def nextDelay(retry: ConflictRetry, started: FiniteDuration, attempts: Int): IO[Option[FiniteDuration]] =
    IO.monotonic.map(now => retry.policy.delayAfter(attempts).filter(delay => now - started + delay <= retry.maxTime))

  private def tryOnce[S <: B](run: Run[S], key: K)(using RCtx): EitherIO[WriteFailure[E], (Change[S], O[S])] =
    for {
      loaded   <- failed(loader.load(key))
      before   <- failed(narrowed(run.command, key, loaded))
      _        <- failed(guard.check(run.command, key, loaded.map(_.state), run.origin))
      outcome  <- failed(run.command.compute(key, before)(using summon[RCtx], errors).run)
      enriched <- failed(enricher.enrich(key, Change.of(before, outcome.after, equivalence), outcome))
      change    = Change.of(before, enriched.after, equivalence)
      _        <- written(key, change, enriched, loaded.flatMap(_.version))
    } yield (change, enriched)

  private def narrowed[S <: B](
    command: CqrsCommand[K, B, S, O, E, RCtx],
    key:     K,
    loaded:  Option[Loaded[B]]
  ): EitherIO[E, Option[S]] =
    loaded.fold(EitherT.rightT[IO, E](Option.empty[S]))(found =>
      EitherT.fromOption[IO](command.stateType.narrow(found.state), errors.notFound(key)).map(Option(_))
    )

  private def written[S <: B](
    key:      K,
    change:   Change[S],
    outcome:  O[S],
    expected: Option[Version]
  ): EitherIO[WriteFailure[E], Unit] =
    if (change.hasChanged) writer.write(key, change, outcome, expected) else EitherT.rightT[IO, WriteFailure[E]](())

  private def withEffects[S <: B](run: Run[S], key: K, change: Change[S], outcome: O[S])(using Ctx): EitherIO[E, Unit] =
    EitherT(effects(key, change, outcome).value.flatMap {
      case Left(error) => recovered(run, key, change, outcome, error)
      case Right(done) => IO.pure(Right(done))
    })

  private def recovered[S <: B](run: Run[S], key: K, change: Change[S], outcome: O[S], error: E)(using
    Ctx
  ): IO[Either[E, Unit]] =
    effects.recover(key, change, outcome, error).value.flatMap {
      case Left(unrecovered) =>
        run.instruments.effectsFailures.increment("command" -> run.command.commandName).as(
          Left(errors.effectsFailed(key, unrecovered))
        )
      case Right(done)       => IO.pure(Right(done))
    }

  private def failed[A](step: EitherIO[E, A]): EitherIO[WriteFailure[E], A] = step.leftMap(WriteFailure.Failed(_))

  private case class Run[S <: B](
    command:     CqrsCommand[K, B, S, O, E, RCtx],
    origin:      CommandOrigin,
    retry:       ConflictRetry,
    instruments: CqrsInstruments
  )
}
