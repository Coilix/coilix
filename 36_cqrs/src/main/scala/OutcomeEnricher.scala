package dev.coilix.cqrs

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.common.EitherIO

/**
 * Adds to the outcome of a command before it is saved, such as the events or commands of the reactions of the application to
 * the change; the station after the logic of the command. It only reads, so a retry after a conflict runs it again safely.
 *
 * It keeps the state after the command: the line computes the change again from the outcome it returns.
 */
trait OutcomeEnricher[K, B, O[+X] <: Outcome[X], E, RCtx] {

  /** The outcome with what the enricher adds. */
  def enrich[S <: B](key: K, change: Change[S], outcome: O[S])(using RCtx): EitherIO[E, O[S]]
}

/** Ready-made enrichers. */
object OutcomeEnricher {

  /** The enricher that returns the outcome as it is. */
  def identity[K, B, O[+X] <: Outcome[X], E, RCtx]: OutcomeEnricher[K, B, O, E, RCtx] =
    new OutcomeEnricher[K, B, O, E, RCtx] {
      override def enrich[S <: B](key: K, change: Change[S], outcome: O[S])(using RCtx): EitherIO[E, O[S]] =
        EitherT.rightT[IO, E](outcome)
    }
}
