package dev.coilix.processing

/**
 * What a step of a [[dev.coilix.processing.StatefulProcessor]] does with the state of a key and what it emits.
 *
 * Coilix stores or removes the state before it emits the results, and acknowledges the element only after both, so a step
 * runs again after a failure and must be idempotent. The constructors allow only these combinations, so an element can never
 * be acknowledged with a changed state that was not stored:
 *
 * ```scala
 * override def step(session: Session, telemetry: Telemetry, context: ElementContext): IO[Step[Session, SessionClosed]] =
 *   IO.pure(if (telemetry.ignitionOff) Step.done(List(SessionClosed(session))) else Step.update(session.record(telemetry)))
 * ```
 *
 * @param state
 *   the state after the step, `None` when it is removed
 * @param emitted
 *   the results to emit
 * @param stored
 *   whether the state changed and is stored
 */
case class Step[+S, +R] private (state: Option[S], emitted: List[R], stored: Boolean)

/** The steps of a stateful processor. */
object Step {

  /** The state stays as it is and nothing is emitted. */
  def keep[S](state: S): Step[S, Nothing] = Step(Some(state), Nil, stored = false)

  /** The state changes to `state`, which is stored, and `emit` follows. */
  def update[S, R](state: S, emit: List[R] = Nil): Step[S, R] = Step(Some(state), emit, stored = true)

  /** The work on the key is done: its state is removed and `emit` follows. */
  def done[R](emit: List[R] = Nil): Step[Nothing, R] = Step(None, emit, stored = true)
}
