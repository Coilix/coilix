package dev.coilix.common
package id

case class LineId(value: String) extends AnyVal with Identifier

object LineId extends IdType[LineId](TypeCode(3))
