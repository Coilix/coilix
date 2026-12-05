package dev.coilix.cqrs

/**
 * What the logic of a command returns: the only thing the command line knows about it is the state after the command.
 *
 * The application extends it with what its own stations handle, such as events, follow-up commands or scheduled commands,
 * and fixes the type for all its commands in its own base classes:
 *
 * ```scala
 * case class ShopOutcome[+S](after: Option[S], events: List[ShopEvent] = Nil) extends Outcome[S]
 * ```
 *
 * [[dev.coilix.cqrs.StateOutcome]] is the outcome with nothing but the state.
 */
trait Outcome[+S] {

  /** The state after the command, `None` when the key has no state, such as after a deletion. */
  def after: Option[S]
}
