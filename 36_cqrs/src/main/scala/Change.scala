package dev.coilix.cqrs

/**
 * The state under the key of a command before and after it, and what kind of change that is.
 *
 * @param before
 *   the state before the command, `None` when the key had none
 * @param after
 *   the state after the command, `None` when the key has none, such as after a deletion
 * @param kind
 *   what the command did
 */
case class Change[+S](before: Option[S], after: Option[S], kind: ChangeKind) {

  /** Whether the command changed, created or removed the state. */
  def hasChanged: Boolean = kind != ChangeKind.NoChange

  /** Whether the part of the state picked by `part` differs before and after the command, also when one side has no state. */
  def differs[A](part: S => A): Boolean = before.map(part) != after.map(part)
}

/** Builds changes. */
object Change {

  /** The change between `before` and `after`, with the kind decided by `equivalence`. */
  def of[S](before: Option[S], after: Option[S], equivalence: StateEquivalence[S]): Change[S] =
    Change(before, after, kindOf(before, after, equivalence))

  private def kindOf[S](before: Option[S], after: Option[S], equivalence: StateEquivalence[S]): ChangeKind =
    (before, after) match {
      case (None, None)               => ChangeKind.NoChange
      case (None, Some(_))            => ChangeKind.Created
      case (Some(_), None)            => ChangeKind.Deleted
      case (Some(old), Some(updated)) => if (equivalence.same(old, updated)) ChangeKind.NoChange else ChangeKind.Updated
    }
}
