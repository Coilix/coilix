package dev.coilix.cqrs

/**
 * Tells whether two states count as the same, so that a command which returns an equal state changed nothing.
 *
 * The command line compares the state before a command with the state after it and saves nothing for a
 * [[dev.coilix.cqrs.ChangeKind.NoChange]]. A state that carries metadata, such as the time of the last change, compares the
 * states without it:
 *
 * ```scala
 * val equivalence = StateEquivalence.by[Order, Order](_.copy(changedAt = None))
 * ```
 */
trait StateEquivalence[-S] {

  /** Whether `before` and `after` are the same state. */
  def same(before: S, after: S): Boolean
}

/** Ready-made equivalences. */
object StateEquivalence {

  /** Compares the states with `==`. */
  def natural[S]: StateEquivalence[S] =
    new StateEquivalence[S] {
      override def same(before: S, after: S): Boolean = before == after
    }

  /** Compares what `view` makes of the states with `==`. */
  def by[S, V](view: S => V): StateEquivalence[S] =
    new StateEquivalence[S] {
      override def same(before: S, after: S): Boolean = view(before) == view(after)
    }
}
