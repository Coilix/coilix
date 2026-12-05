package dev.coilix.cqrs

/**
 * A command that changes an existing state; a key without a state, or with a state of another type, fails with
 * `notFound`.
 *
 * ```scala
 * case class RenameProduct(id: RecordId, name: String) extends ShopUpdate[Product] {
 *   def key(using ShopReader) = id
 *   def update(product: Product)(using ShopReader) = ShopOutcome.set(product.copy(name = name))
 * }
 * ```
 */
trait UpdateCommand[K, B, S <: B, O[+X] <: Outcome[X], E, RCtx] extends CqrsCommand[K, B, S, O, E, RCtx] {

  /** The outcome for the existing state. */
  def update(existing: S)(using RCtx): Step[E, O[S]]

  final override def compute(key: K, before: Option[S])(using context: RCtx, errors: CommandErrors[K, E]): Step[E, O[S]] =
    before.fold(Step.fail(errors.notFound(key)))(update)
}
