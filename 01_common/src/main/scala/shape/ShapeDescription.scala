package dev.coilix.common
package shape

import scala.quoted.Expr

/**
 * A [[dev.coilix.common.shape.Shape]] as [[dev.coilix.common.shape.ShapeReader]] reads it at compile time, for the macros of
 * the handles: field names checked against the type, and the functions of the description as expressions to splice.
 *
 * @param removed
 *   the fields left out of the written form
 * @param renamed
 *   the names of the fields written under another name, from the name of the field to the written name
 * @param added
 *   the fields that the type does not have
 * @param beforeEncode
 *   the changes before writing, functions `A => A` in order
 * @param afterDecode
 *   the changes after reading, functions `A => A` in order
 */
case class ShapeDescription(
  removed:      List[RemovedField]  = Nil,
  renamed:      Map[String, String] = Map.empty,
  added:        List[AddedField]    = Nil,
  beforeEncode: List[Expr[Any]]     = Nil,
  afterDecode:  List[Expr[Any]]     = Nil
) {

  /** Whether the description removes, renames or adds fields or changes values, which applies only to a case class. */
  def changesFields: Boolean =
    removed.nonEmpty || renamed.nonEmpty || added.nonEmpty || beforeEncode.nonEmpty || afterDecode.nonEmpty

  /** The name under which the field `name` is written. */
  def writtenName(name: String): String =
    renamed.getOrElse(name, name)

  /** The removal of the field `name`, if the description removes it. */
  def removal(name: String): Option[RemovedField] =
    removed.find(_.name == name)
}
