package dev.coilix.common
package validation

import dev.coilix.common.i18n.MessageArgument
import dev.coilix.common.i18n.MessageDefinition
import dev.coilix.common.i18n.MessageTemplate

/**
 * Creates violations whose message contains values taken from the validated data.
 *
 * Every `%s` in the template is replaced, in order, by the result of one argument function.
 *
 * ```scala
 * import dev.coilix.common.validation.ViolationTemplate
 *
 * val nameTooLong = ViolationTemplate[Int]("Name must have at most %s characters")(_.toString)
 * val personTooYoung = ViolationTemplate[Person]("%s is %s, but must be at least 18")(_.name, _.age.toString)
 *
 * nameTooLong(40).message
 * personTooYoung.template  // {name} is {age}, but must be at least 18
 * ```
 *
 * `ViolationTemplate(template)(arguments)` takes the code from the name of the `val`, here `name.too.long`, after the prefix of
 * the enclosing [[dev.coilix.common.i18n.MessageCatalog]], and checks the template against the arguments when the code
 * compiles. Each placeholder is named after the field its function reads, or after its position when it reads none, as in
 * [[dev.coilix.common.i18n.MessageTemplate]]. The constructor sets the code explicitly and checks the template when it runs.
 *
 * @param code
 *   the code of every created violation
 * @param format
 *   the message with one `%s` for each argument
 * @param arguments
 *   the named functions that turn the input into the inserted values
 * @throws java.lang.IllegalArgumentException
 *   if the number of `%s` placeholders differs from the number of arguments, or the template contains another format specifier
 */
case class ViolationTemplate[T](code: String, format: String, arguments: List[MessageArgument[T]]) extends MessageDefinition {

  private val definition = MessageTemplate[T](code, format, arguments)

  override def key: String = code

  override def template: String = definition.template

  override def placeholders: List[String] = definition.placeholders

  /** A violation with the values computed from `input`. */
  def apply(input: T): Violation = {
    val message = definition(input)
    Violation(code, message.default, arguments.map(argument => argument.name -> message.arguments(argument.name)))
  }
}

/** Creates templates whose code comes from the name of the `val` that holds them. */
object ViolationTemplate {

  /**
   * A template whose code is the name of the enclosing `val`, after the prefix of the enclosing catalog.
   *
   * Compilation fails when `template` is not a string literal, contains a format specifier other than `%s`, has a different
   * number of `%s` than `arguments`, has two arguments that read the same field, or when the result is not assigned directly
   * to a `val` or `lazy val`.
   */
  inline def apply[T](inline template: String)(inline arguments: (T => String)*): ViolationTemplate[T] =
    ${ ViolationMacros.template[T]('template, 'arguments) }
}
