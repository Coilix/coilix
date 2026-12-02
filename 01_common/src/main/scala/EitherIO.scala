package dev.coilix.common

import cats.data.EitherT
import cats.effect.IO

/**
 * An `IO` with an expected error `E`, the form of the predictable failures of Coilix and its modules, such as a refused token or
 * a resource Keycloak does not have. It is the same type as `EitherT[IO, E, A]`, so both forms mix freely:
 *
 * ```scala
 * def find(id: OrderId): EitherIO[OrderError, Order] =
 *   EitherIO.fromOption(orders.get(id), OrderError.Unknown(id))
 * ```
 */
type EitherIO[E, A] = EitherT[IO, E, A]

/** Builds [[dev.coilix.common.EitherIO]] without naming `IO`. */
object EitherIO {

  /** The successful result `value`. */
  def right[E, A](value: A): EitherIO[E, A] = EitherT.rightT[IO, E](value)

  /** The expected error `error`. */
  def left[E, A](error: E): EitherIO[E, A] = EitherT.leftT[IO, A](error)

  /** The result or error of `either`. */
  def fromEither[E, A](either: Either[E, A]): EitherIO[E, A] = EitherT.fromEither[IO](either)

  /** The value of `option`, or `error` without one. */
  def fromOption[E, A](option: Option[A], error: => E): EitherIO[E, A] = EitherT.fromOption[IO](option, error)

  /** The result of `io` as a success; a failure of `io` stays a failure of the `IO`. */
  def liftF[E, A](io: IO[A]): EitherIO[E, A] = EitherT.liftF(io)

  /** The result of `io`, which already holds the error or the result. */
  def apply[E, A](io: IO[Either[E, A]]): EitherIO[E, A] = EitherT(io)
}
