package dev.coilix.cqrs

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.common.EitherIO

/**
 * Decides whether the caller may run a command on the loaded state; the station after the loading and before the logic of
 * the command, run again on every retry.
 *
 * The application writes the rules, such as whether the principal may see the state at all:
 *
 * ```scala
 * case class TenantGuard() extends AccessGuard[RecordId, ShopRecord, ShopError, ShopReader] {
 *   def check(command: AnyCommand, key: RecordId, before: Option[ShopRecord], origin: CommandOrigin)(using ShopReader) =
 *     EitherIO.fromEither(Either.cond(before.forall(_.tenant == summon[ShopReader].tenant), (), ShopError.Forbidden(key)))
 * }
 * ```
 */
trait AccessGuard[K, B, E, RCtx] {

  /**
   * Succeeds when the command may run.
   *
   * @param before
   *   the state under the key, `None` when it has none, such as for a new state
   */
  def check(command: AnyCommand, key: K, before: Option[B], origin: CommandOrigin)(using RCtx): EitherIO[E, Unit]
}

/** Ready-made guards. */
object AccessGuard {

  /** The guard that lets every command run. */
  def allowAll[K, B, E, RCtx]: AccessGuard[K, B, E, RCtx] =
    new AccessGuard[K, B, E, RCtx] {
      override def check(command: AnyCommand, key: K, before: Option[B], origin: CommandOrigin)(using RCtx): EitherIO[E, Unit] =
        EitherT.rightT[IO, E](())
    }
}
