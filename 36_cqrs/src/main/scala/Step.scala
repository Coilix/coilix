package dev.coilix.cqrs

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.common.EitherIO
import scala.language.implicitConversions

/**
 * What a method of a command returns: a value, an `IO` of it or an `EitherIO` with the error of the application.
 *
 * The conversions of this object turn each of them into a step, so the logic returns the plainest form that fits and needs
 * no language import:
 *
 * ```scala
 * def update(product: Product)(using ShopReader): Step[ShopError, ShopOutcome[Product]] =
 *   ShopOutcome.set(product.copy(name = name))
 * ```
 *
 * @param run
 *   the step as an `EitherIO`
 */
case class Step[E, A](run: EitherIO[E, A])

/** Creates steps and converts values to them. */
object Step {

  /** The step that succeeds with `value`. */
  def pure[E, A](value: A): Step[E, A] = Step(EitherT.rightT[IO, E](value))

  /** The step that fails with `error`. */
  def fail[E, A](error: E): Step[E, A] = Step(EitherT.leftT[IO, A](error))

  /** A value as a step that succeeds with it. */
  implicit def fromValue[E, A](value: A): Step[E, A] = pure(value)

  /** An `IO` as a step that succeeds with its result. */
  implicit def fromIO[E, A](effect: IO[A]): Step[E, A] = Step(EitherT.liftF[IO, E, A](effect))

  /** An `EitherIO` as a step. */
  implicit def fromEitherIO[E, A](either: EitherIO[E, A]): Step[E, A] = Step(either)
}
