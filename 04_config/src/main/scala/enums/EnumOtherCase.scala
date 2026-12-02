package dev.coilix.config
package enums

import java.lang.reflect.Method

/**
 * The case of an open enum, marked with [[dev.coilix.annotation.EnumOther]], that holds a name no other case has.
 *
 * @param caseClass
 *   the class of the case, with one constructor parameter of type `String`
 */
case class EnumOtherCase(caseClass: Class[?]) {

  private val companion: Class[?] = Class.forName(s"${caseClass.getName}$$", true, caseClass.getClassLoader)
  private val module:    AnyRef   = companion.getField("MODULE$").get(companion)
  private val factory:   Method   = companion.getMethod("apply", classOf[String])

  /** The case holding `name`. */
  def create(name: String): AnyRef =
    factory.invoke(module, name)

  /** The name that `value` holds, if it is this case. */
  def nameOf(value: AnyRef): Option[String] =
    value match {
      case product: Product if caseClass.isInstance(value) =>
        product.productElement(0) match {
          case name: String => Some(name)
          case _ => None
        }
      case _ => None
    }
}
