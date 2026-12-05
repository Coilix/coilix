package dev.coilix.cqrs

/** The outcome with nothing but the state after the command, for applications whose stations need nothing more. */
case class StateOutcome[+S](after: Option[S]) extends Outcome[S]

/** Builds outcomes with only the state. */
object StateOutcome {

  /** The outcome that keeps `state` under the key. */
  def set[S](state: S): StateOutcome[S] = StateOutcome(Some(state))

  /** The outcome that leaves the key without a state. */
  val removed: StateOutcome[Nothing] = StateOutcome(None)
}
