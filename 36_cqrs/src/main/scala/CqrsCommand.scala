package dev.coilix.cqrs

import dev.coilix.common.validation.Violation

/**
 * A command that changes the state under one key; the base of [[dev.coilix.cqrs.CreateCommand]],
 * [[dev.coilix.cqrs.UpdateCommand]], [[dev.coilix.cqrs.DeleteCommand]] and [[dev.coilix.cqrs.UpsertCommand]], which
 * implement [[compute]] for the usual kinds of commands.
 *
 * Every command passes the same stations of its [[dev.coilix.cqrs.CommandLine]]: its [[violations]], [[validate]], its
 * [[key]], the loading of the state, the [[dev.coilix.cqrs.AccessGuard]], [[compute]], the enrichment, the saving and the
 * effects. The command itself only holds its logic and these methods; all of them get the read-only context `RCtx`, so the
 * logic cannot write anything before the line saves the state.
 *
 * The application fixes the types once in its own base classes, and each command names only the type of its state:
 *
 * ```scala
 * abstract class ShopUpdate[S <: ShopRecord](using StateType[ShopRecord, S])
 *     extends UpdateCommand[RecordId, ShopRecord, S, ShopOutcome, ShopError, ShopReader]
 *
 * case class RenameProduct(id: RecordId, name: String) extends ShopUpdate[Product] {
 *   def key(using ShopReader) = id
 *   def update(product: Product)(using ShopReader) = ShopOutcome.set(product.copy(name = name))
 * }
 * ```
 *
 * The methods return a [[dev.coilix.cqrs.Step]], to which a plain value, an `IO` or an `EitherIO` converts, so they return
 * plain values where they cannot fail.
 *
 * @tparam K
 *   the key of the state
 * @tparam B
 *   the base type of the states of the command line
 * @tparam S
 *   the type of the state of this command
 * @tparam O
 *   the outcome of the application
 * @tparam E
 *   the error of the application
 * @tparam RCtx
 *   the read-only context of the application
 */
trait CqrsCommand[K, B, S <: B, O[+X] <: Outcome[X], E, RCtx](using types: StateType[B, S]) extends AnyCommand {

  /** The base type of the states of the line and the type of the state of this command. */
  def stateType: StateType[B, S] = types

  override def stateBase: Class[?] = stateType.base.runtimeClass

  /** The key of the state that the command changes. */
  def key(using RCtx): Step[E, K]

  /**
   * The rules the command breaks, all of them, checked before anything is loaded; by default none. A command with a
   * validator returns its violations:
   *
   * ```scala
   * override def violations = RenameProduct.validator.violations(this)
   * ```
   */
  def violations: List[Violation] = Nil

  /** Checks the command against what the context can read, after [[violations]] and before [[key]]; by default succeeds. */
  def validate(using RCtx): Step[E, Unit] = Step.pure(())

  /** The retries after a conflict for this command, instead of those of the caller or the configuration; by default none. */
  def conflictRetry: Option[ConflictRetry] = None

  /**
   * The outcome of the command for the state before it.
   *
   * @param key
   *   the key from [[key]]
   * @param before
   *   the state under the key, `None` when it has none
   */
  def compute(key: K, before: Option[S])(using context: RCtx, errors: CommandErrors[K, E]): Step[E, O[S]]

  /** Fails the logic with `error`. */
  protected def fail[A](error: E): Step[E, A] = Step.fail(error)
}
