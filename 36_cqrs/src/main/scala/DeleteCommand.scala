package dev.coilix.cqrs

/**
 * A command that removes an existing state: its outcome has no state after the command, so the change is
 * [[dev.coilix.cqrs.ChangeKind.Deleted]]. Whether the store removes the state or marks it as removed is up to its
 * [[dev.coilix.cqrs.StateWriter]].
 *
 * ```scala
 * case class DropCart(id: RecordId) extends ShopDelete[Cart] {
 *   def key(using ShopReader) = id
 *   def delete(cart: Cart)(using ShopReader) = ShopOutcome.removed
 * }
 * ```
 */
trait DeleteCommand[K, B, S <: B, O[+X] <: Outcome[X], E, RCtx] extends CqrsCommand[K, B, S, O, E, RCtx] {

  /** The outcome that removes the existing state, with `after = None`. */
  def delete(existing: S)(using RCtx): Step[E, O[S]]

  /**
   * The outcome when the key has no state; by default the command fails with `notFound`. A command for which a missing state
   * is fine returns an outcome without a state, which is a [[dev.coilix.cqrs.ChangeKind.NoChange]].
   */
  def whenMissing(key: K)(using context: RCtx, errors: CommandErrors[K, E]): Step[E, O[S]] =
    Step.fail(errors.notFound(key))

  final override def compute(key: K, before: Option[S])(using context: RCtx, errors: CommandErrors[K, E]): Step[E, O[S]] =
    before.fold(whenMissing(key))(delete)
}
