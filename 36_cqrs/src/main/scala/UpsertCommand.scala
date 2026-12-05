package dev.coilix.cqrs

/**
 * A command that handles the key with and without a state itself.
 *
 * ```scala
 * case class CountVisit(page: RecordId) extends ShopUpsert[Counter] {
 *   def key(using ShopReader) = page
 *   def upsert(before: Option[Counter])(using ShopReader) =
 *     ShopOutcome.set(before.fold(Counter(page, 1))(counter => counter.copy(count = counter.count + 1)))
 * }
 * ```
 */
trait UpsertCommand[K, B, S <: B, O[+X] <: Outcome[X], E, RCtx] extends CqrsCommand[K, B, S, O, E, RCtx] {

  /** The outcome for the state before the command, `None` when the key has none. */
  def upsert(before: Option[S])(using RCtx): Step[E, O[S]]

  final override def compute(key: K, before: Option[S])(using context: RCtx, errors: CommandErrors[K, E]): Step[E, O[S]] =
    upsert(before)
}
