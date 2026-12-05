package dev.coilix.cqrs

import dev.coilix.common.validation.Violation

/**
 * Makes the errors of the command line in the error type `E` of the application, so that its callers see one type of error.
 *
 * The application gives it once for its error type, next to its command line:
 *
 * ```scala
 * given CommandErrors[OrderId, ShopError] with {
 *   def invalid(violations: List[Violation]) = ShopError.Invalid(violations)
 *   def notFound(key: OrderId)               = ShopError.NoOrder(key)
 *   def alreadyExists(key: OrderId)          = ShopError.DuplicateOrder(key)
 *   def conflict(key: OrderId)               = ShopError.Busy(key)
 *   def effectsFailed(key: OrderId, cause: ShopError) = ShopError.SavedWithoutEffects(key, cause)
 * }
 * ```
 */
trait CommandErrors[-K, E] {

  /** The command broke the rules of its validator. */
  def invalid(violations: List[Violation]): E

  /** The command needs a state, but `key` has none, or the state under it is of another type. */
  def notFound(key: K): E

  /** The command creates a state, but `key` already has one. */
  def alreadyExists(key: K): E

  /** Other commands kept changing the state under `key` until the retries ran out. */
  def conflict(key: K): E

  /** The state under `key` was saved, but the effects after saving failed with `cause`. */
  def effectsFailed(key: K, cause: E): E
}

/** The errors in [[dev.coilix.cqrs.CommandFailure]]. */
object CommandErrors {

  /** The errors as [[dev.coilix.cqrs.CommandFailure]], with the keys as text. */
  given failures: CommandErrors[Any, CommandFailure] =
    new CommandErrors[Any, CommandFailure] {
      override def invalid(violations: List[Violation]): CommandFailure = CommandFailure.Invalid(violations)

      override def notFound(key: Any): CommandFailure = CommandFailure.NotFound(key.toString)

      override def alreadyExists(key: Any): CommandFailure = CommandFailure.AlreadyExists(key.toString)

      override def conflict(key: Any): CommandFailure = CommandFailure.Conflict(key.toString)

      override def effectsFailed(key: Any, cause: CommandFailure): CommandFailure =
        CommandFailure.EffectsFailed(key.toString, cause)
    }
}
