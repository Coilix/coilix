package dev.coilix.common
package shape

/**
 * How the written form of a type differs from its fields: removed, renamed and added fields, changes before writing and after
 * reading, and how the cases of a sealed type are told apart.
 *
 * A shape is described once and read at compile time by the macros of the handles that write the type, such as
 * `JsonObject.shaped` of the `json` module, so the same description serves every format. Fields are chosen with selectors
 * such as `_.internalId`, which the macro checks against the fields of the type:
 *
 * ```scala
 * case class Vehicle(vin: Vin, internalId: Long, registeredAt: Instant, mileage: Int = 0)
 *
 * object Vehicle {
 *   given JsonObject[Vehicle] = JsonObject.shaped(
 *     Shape[Vehicle]
 *       .removeField(_.internalId, readAs = 0L)
 *       .renameField(_.registeredAt, "since")
 *       .addField("kind", _ => "car")
 *   )
 * }
 * ```
 *
 * The macro reads the calls as they are written, so the shape is passed directly to it, not kept in a `val`.
 *
 * @param steps
 *   the changes, in the order they were described
 * @tparam A
 *   the type whose written form the shape describes
 */
case class Shape[A](steps: List[ShapeStep[A]]) {

  /**
   * Leaves the field out of the written form. A handle that also reads the type takes the default value of the field, `None`
   * for an `Option` or `NoEdit` for an `EditOption`; any other field needs the overload with `readAs`.
   */
  def removeField[F](field: A => F): Shape[A] =
    adding(ShapeStep.RemoveField(field, None))

  /** Leaves the field out of the written form; a handle that also reads the type gives it `readAs`. */
  def removeField[F](field: A => F, readAs: F): Shape[A] =
    adding(ShapeStep.RemoveField(field, Some(readAs)))

  /** Writes and reads the field under `name`. */
  def renameField[F](field: A => F, name: String): Shape[A] =
    adding(ShapeStep.RenameField(field, name))

  /** Writes a field `name` that the type does not have, computed from the value; reading ignores it. */
  def addField[V](name: String, value: A => V): Shape[A] =
    adding(ShapeStep.AddField(name, value))

  /** Changes the value before it is written, for example to round or mask a field. */
  def beforeEncode(change: A => A): Shape[A] =
    adding(ShapeStep.BeforeEncode(change))

  /** Changes the value after it is read, for example to normalize a field. */
  def afterDecode(change: A => A): Shape[A] =
    adding(ShapeStep.AfterDecode(change))

  private def adding(step: ShapeStep[A]): Shape[A] =
    Shape(steps :+ step)
}

/** Starts the description of a shape. */
object Shape {

  /** The shape of `A` without changes. */
  def apply[A]: Shape[A] = Shape[A](Nil)
}
