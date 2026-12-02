package dev.coilix.common
package validation

import dev.coilix.common.i18n.MessageMacros
import scala.quoted.Expr
import scala.quoted.Quotes
import scala.quoted.Type

/** Compile-time checks behind `Violation(message)` and `ViolationTemplate(template)(arguments)`. */
private[validation] object ViolationMacros {

  def violation(message: Expr[String])(using quotes: Quotes): Expr[Violation] = {
    val text = MessageMacros.literal(message, "Violation message")
    if (text.isEmpty) quotes.reflect.report.errorAndAbort("Violation message must not be empty")
    if (text.contains("%")) quotes.reflect.report.errorAndAbort(
      "Violation message must not contain %, use ViolationTemplate for messages with values"
    )
    '{ new Violation(${ MessageMacros.key("Violation") }, ${ Expr(text) }) }
  }

  def template[T: Type](template: Expr[String], arguments: Expr[Seq[T => String]])(using
    quotes: Quotes
  ): Expr[ViolationTemplate[T]] = {
    val text = MessageMacros.literal(template, "Violation template")
    '{
      new ViolationTemplate[T](
        ${ MessageMacros.key("ViolationTemplate") },
        ${ Expr(text) },
        ${ MessageMacros.named[T](text, arguments, "Violation template") }
      )
    }
  }
}
