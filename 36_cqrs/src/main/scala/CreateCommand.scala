package dev.coilix.cqrs

/**
 * A command that creates the state under its key; [[onExist]] decides what happens when the key already has one.
 *
 * ```scala
 * case class OpenOrder(id: OrderId, customer: CustomerId) extends ShopCreate[Order] {
 *   def key(using ShopReader) = id
 *   def create(using ShopReader) = ShopOutcome.set(Order(id, customer))
 * }
 * ```
 */
trait CreateCommand[K, B, S <: B, O[+X] <: Outcome[X], E, RCtx] extends CqrsCommand[K, B, S, O, E, RCtx] {

  /** What happens when the key already has a state; by default the command fails with `alreadyExists`. */
  def onExist: OnExist = OnExist.Abort

  /** The outcome with the new state. */
  def create(using RCtx): Step[E, O[S]]

  /** The outcome for the existing state with [[dev.coilix.cqrs.OnExist.UpdateIfExist]]; by default the same as [[create]]. */
  def update(existing: S)(using RCtx): Step[E, O[S]] = create

  final override def compute(key: K, before: Option[S])(using context: RCtx, errors: CommandErrors[K, E]): Step[E, O[S]] =
    before.fold(create)(existing => onExisting(key, existing))

  private def onExisting(key: K, existing: S)(using context: RCtx, errors: CommandErrors[K, E]): Step[E, O[S]] =
    onExist match {
      case OnExist.Abort         => Step.fail(errors.alreadyExists(key))
      case OnExist.UpdateIfExist => update(existing)
      case OnExist.Replace       => create
    }
}
