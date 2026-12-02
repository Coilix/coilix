package dev.coilix.config
package enums

import dev.coilix.common.ClassTags.runtimeTypeOf
import scala.reflect.ClassTag

/** Recognizes [[dev.coilix.annotation.Enumerated]] enums and lists their cases with names. */
trait EnumResolver {

  /** Whether `candidate` is an enum annotated with [[dev.coilix.annotation.Enumerated]]. */
  def isEnum(candidate: Class[?]): Boolean

  /**
   * Describes the cases of `enumType`.
   *
   * @throws dev.coilix.config.enums.InvalidEnumException
   *   if `enumType` is not an annotated enum, or two of its cases share a name or alias
   */
  def resolve(enumType: Class[?]): EnumDefinition
}

/**
 * Provides the default [[dev.coilix.config.enums.EnumResolver]].
 *
 * The resolver is needed while the configuration itself is read, so it cannot be replaced through a `class` key.
 */
object EnumResolver {

  /** The resolver that reads Scala 3 enums by reflection. */
  def default: EnumResolver =
    ReflectiveEnumResolver()

  /**
   * The name of a case of an [[dev.coilix.annotation.Enumerated]] enum, as the configuration and JSON write it, for example
   * for a query parameter.
   *
   * ```scala
   * EnumResolver.nameOf(Channel.Sms) // "sms"
   * ```
   */
  def nameOf[E <: AnyRef: ClassTag](value: E): String =
    default.resolve(runtimeTypeOf[E]).nameOf(value)

  /**
   * The case of an [[dev.coilix.annotation.Enumerated]] enum with the name or alias `name`, for example from a list of names
   * in one setting.
   *
   * @throws dev.coilix.config.enums.UnknownEnumValueException
   *   with the allowed names, if no case has this name and the enum is not open
   */
  def valueOf[E <: AnyRef: ClassTag](name: String): E =
    default.resolve(runtimeTypeOf[E]).valueOf(name) match {
      case value: E => value
      case other => throw IllegalArgumentException(s"$other is not a ${runtimeTypeOf[E].getName}")
    }
}
