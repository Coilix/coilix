package dev.coilix.common
package shape

import scala.quoted.Expr

/**
 * A field that a [[dev.coilix.common.shape.ShapeDescription]] leaves out of the written form.
 *
 * @param name
 *   the name of the field
 * @param readAs
 *   the value the field gets when the type is read, when the description gives one
 */
case class RemovedField(name: String, readAs: Option[Expr[Any]])
