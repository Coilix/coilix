package dev.coilix.json

import dev.coilix.common.shape.ShapeDescription
import scala.quoted.Type

/**
 * How one type is written or read as JSON, as plain data that [[dev.coilix.json.JsonPlanner]] reads from the types before
 * [[dev.coilix.json.JsonMacro]] generates code from it.
 */
private[json] enum JsonPlan {

  /** The planned type. */
  def tpe: Type[?]

  /** A type with its own given encoder or decoder. */
  case Existing(tpe: Type[?])

  /** The derived type itself, in a field of a recursive type, written by the handle being derived. */
  case Recursive(tpe: Type[?])

  /** A [[dev.coilix.annotation.ValueType]] written as its field `field`. */
  case Value(tpe: Type[?], field: String, inner: JsonPlan)

  /** An enum without parameters written as the name of its case; `cases` name the cases of an enum without `@Enumerated`. */
  case Named(tpe: Type[?], annotated: Boolean, cases: List[String])

  /** An `Option` of `inner`. */
  case Optional(tpe: Type[?], inner: JsonPlan)

  /** A `List`, `Vector`, `Set` or `Seq` of `inner`. */
  case Many(tpe: Type[?], inner: JsonPlan)

  /** A `Map` from text to `inner`. */
  case Keyed(tpe: Type[?], inner: JsonPlan)

  /** An [[dev.coilix.common.edit.EditOption]] of `inner`. */
  case Edit(tpe: Type[?], inner: JsonPlan)

  /** A case class written as an object of its fields, in order, changed by `shape`. */
  case Record(tpe: Type[?], fields: List[(String, JsonPlan)], shape: ShapeDescription = ShapeDescription())

  /** A field that the shape of its case class removes, which is neither written nor read. */
  case Omitted(tpe: Type[?])

  /** A sealed type whose cases are told apart by `encoding`. */
  case Choice(tpe: Type[?], cases: List[JsonCase], encoding: ChoiceEncoding)

  /** A case object or a case of an enum without parameters, inside a [[Choice]]. */
  case Singleton(tpe: Type[?])
}
