package dev.coilix.common
package shape

/** One change described by a [[dev.coilix.common.shape.Shape]]. */
enum ShapeStep[A] {

  /** Leaves out the field chosen by `field`, given `readAs` when the type is read. */
  case RemoveField[A, F](field: A => F, readAs: Option[F]) extends ShapeStep[A]

  /** Writes and reads the field chosen by `field` under `name`. */
  case RenameField[A, F](field: A => F, name: String) extends ShapeStep[A]

  /** Writes a field `name` computed by `value`. */
  case AddField[A, V](name: String, value: A => V) extends ShapeStep[A]

  /** Changes the value before it is written. */
  case BeforeEncode(change: A => A)

  /** Changes the value after it is read. */
  case AfterDecode(change: A => A)
}
