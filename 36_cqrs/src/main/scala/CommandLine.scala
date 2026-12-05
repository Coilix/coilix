package dev.coilix.cqrs

import dev.coilix.common.EitherIO
import scala.reflect.ClassTag

/**
 * The stations that every command of one base type of state passes, in a fixed order: the violations of the command, its
 * validation and key, the [[dev.coilix.cqrs.StateLoader]], the [[dev.coilix.cqrs.AccessGuard]], the logic of the command,
 * the [[dev.coilix.cqrs.OutcomeEnricher]], the [[dev.coilix.cqrs.StateWriter]] and the [[dev.coilix.cqrs.OutcomeEffects]].
 * A conflict of versions at the saving runs the stations again from the loading.
 *
 * The application declares one line for each base type of its states as a bean, with its own stations, and sends commands
 * through the [[dev.coilix.cqrs.CommandBus]]:
 *
 * ```scala
 * @Bean
 * def shopLine(store: ShopStore, effects: ShopEffects, guard: TenantGuard): CommandLine[RecordId, ShopRecord, ShopOutcome, ShopError, ShopWriter, ShopReader] =
 *   CommandLine(store, store, ShopContexts(store), guard = guard, effects = effects)
 * ```
 */
trait CommandLine[K, B, O[+X] <: Outcome[X], E, Ctx, RCtx] extends AnyCommandLine {

  /**
   * Runs `command` through the stations.
   *
   * @param retry
   *   the retries after a conflict
   * @param instruments
   *   the metrics of the conflicts and of the failed effects
   */
  def run[S <: B](
    command:     CqrsCommand[K, B, S, O, E, RCtx],
    origin:      CommandOrigin,
    retry:       ConflictRetry,
    instruments: CqrsInstruments
  ): EitherIO[E, Processed[K, S, O[S]]]
}

/** Creates command lines. */
object CommandLine {

  /**
   * The line with the given stations; the ones left out let every command run, keep the outcome, have no effects and compare
   * states with `==`.
   */
  def apply[K, B, O[+X] <: Outcome[X], E, Ctx, RCtx](
    loader:      StateLoader[K, B, E],
    writer:      StateWriter[K, B, O, E],
    contexts:    CommandContextFactory[Ctx, RCtx],
    guard:       AccessGuard[K, B, E, RCtx]        = AccessGuard.allowAll[K, B, E, RCtx],
    enricher:    OutcomeEnricher[K, B, O, E, RCtx] = OutcomeEnricher.identity[K, B, O, E, RCtx],
    effects:     OutcomeEffects[K, B, O, E, Ctx]   = OutcomeEffects.none[K, B, O, E, Ctx],
    equivalence: StateEquivalence[B]               = StateEquivalence.natural[B]
  )(using errors: CommandErrors[K, E], base: ClassTag[B]): DefaultCommandLine[K, B, O, E, Ctx, RCtx] =
    DefaultCommandLine(loader, writer, contexts, guard, enricher, effects, equivalence, errors, base.runtimeClass)
}
