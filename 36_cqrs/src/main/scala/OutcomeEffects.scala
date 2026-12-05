package dev.coilix.cqrs

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.common.EitherIO

/**
 * Carries out what follows from a saved change, such as publishing events, sending follow-up commands or scheduling commands;
 * the last station, with the full context of the application.
 *
 * The application decides the order inside one bean. The saving and the effects are not atomic: when the effects fail,
 * [[recover]] can hand them over to something that retries them later; an error it returns reaches the caller as
 * [[dev.coilix.cqrs.CommandErrors.effectsFailed]], which says that the state is saved.
 */
trait OutcomeEffects[K, B, O[+X] <: Outcome[X], E, Ctx] {

  /** Carries out the effects of the saved change. */
  def apply(key: K, change: Change[B], outcome: O[B])(using Ctx): EitherIO[E, Unit]

  /** Handles the error of [[apply]], such as by keeping the effects for a later try; by default returns the error. */
  def recover(key: K, change: Change[B], outcome: O[B], error: E)(using Ctx): EitherIO[E, Unit] =
    EitherT.leftT[IO, Unit](error)
}

/** Ready-made effects. */
object OutcomeEffects {

  /** No effects. */
  def none[K, B, O[+X] <: Outcome[X], E, Ctx]: OutcomeEffects[K, B, O, E, Ctx] =
    new OutcomeEffects[K, B, O, E, Ctx] {
      override def apply(key: K, change: Change[B], outcome: O[B])(using Ctx): EitherIO[E, Unit] = EitherT.rightT[IO, E](())
    }
}
