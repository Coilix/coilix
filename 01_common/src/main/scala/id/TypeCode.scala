package dev.coilix.common
package id

/**
 * The number of a type of identified objects, such as an entity type, written into every identifier of the type. The
 * number is given by hand in the code and never reused, so a renamed type keeps reading its identifiers.
 *
 * @param value
 *   from 1 to [[dev.coilix.common.id.TypeCode.Max]]
 * @throws java.lang.IllegalArgumentException
 *   when the value is out of range
 */
case class TypeCode(value: Int) {
  require(value >= 1 && value <= TypeCode.Max, s"A type code must be from 1 to ${TypeCode.Max}, got $value")
}

/** The range of type codes. */
object TypeCode {

  /** The highest type code, the largest number of two characters of the alphabet. */
  val Max: Int = IdAlphabet.size * IdAlphabet.size - 1
}
