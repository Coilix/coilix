package dev.coilix.common
package shape

import scala.quoted.Expr
import scala.quoted.Type

/**
 * A field that a [[dev.coilix.common.shape.ShapeDescription]] writes although the type does not have it.
 *
 * @param name
 *   the written name
 * @param value
 *   the function `A => V` that computes the value
 * @param valueType
 *   the type `V` of the value
 */
case class AddedField(name: String, value: Expr[Any], valueType: Type[?])
