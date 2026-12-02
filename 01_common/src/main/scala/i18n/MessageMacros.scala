package dev.coilix.common
package i18n

import scala.quoted.Expr
import scala.quoted.Quotes
import scala.quoted.Type
import scala.quoted.Varargs

/**
 * Compile-time checks behind `MessageText`, `MessageTemplate`, `Violation` and `ViolationTemplate`: the key from the name of
 * the `val` and the catalog prefix, the placeholders of the template and the names of the arguments.
 */
private[common] object MessageMacros {

  private val wordBoundary = "(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])"

  private val conversions = Set("toString", "getName", "getSimpleName", "mkString")

  /** The number of `%s` placeholders of `format`. */
  def formatPlaceholders(format: String): Int = "%s".r.findAllMatchIn(format).size

  /** A `MessageText` with the key of the `val` it is assigned to. */
  def text(text: Expr[String])(using quotes: Quotes): Expr[MessageText] = {
    val literalText = literal(text, "Message text")
    if (literalText.contains("%")) quotes.reflect.report.errorAndAbort(
      "Message text must not contain %, use MessageTemplate for messages with values"
    )
    '{ MessageText(${ key("MessageText") }, ${ Expr(literalText) }) }
  }

  /** A `MessageTemplate` with the key of the `val` it is assigned to and named arguments. */
  def template[T: Type](format: Expr[String], arguments: Expr[Seq[T => String]])(using quotes: Quotes): Expr[MessageTemplate[T]] = {
    val text = literal(format, "Message template")
    '{ MessageTemplate[T](${ key("MessageTemplate") }, ${ Expr(text) }, ${ named[T](text, arguments, "Message template") }) }
  }

  /** The key of the `val` the definition is assigned to, after the prefix of the enclosing catalog. */
  def key(what: String)(using quotes: Quotes): Expr[String] = {
    import quotes.reflect.*
    val owner = definingVal(what)
    val name  = Expr(words(owner.name))
    val outer = owner.owner
    if (outer.isClassDef && outer.typeRef <:< TypeRepr.of[MessageCatalog]) {
      val prefix = Select.unique(This(outer), "keyPrefix").asExprOf[String]
      '{ MessageCatalog.keyOf($prefix, $name) }
    } else name
  }

  /** The arguments of `format`, named after the fields their functions read, after checking their number and names. */
  def named[T: Type](format: String, arguments: Expr[Seq[T => String]], what: String)(using
    quotes: Quotes
  ): Expr[List[MessageArgument[T]]] = {
    val functions = argumentList(arguments)
    checkFormat(format, functions.size, what)
    val names     = functions.zipWithIndex.map((function, index) => argumentName(function).getOrElse(index.toString))
    checkNames(format, names.zip(functions.map(reader)), what)
    Expr.ofList(names.zip(functions).map((name, function) => '{ MessageArgument[T](${ Expr(name) }, $function) }))
  }

  /** The text of a string literal, or a compile error naming `what`. */
  def literal(text: Expr[String], what: String)(using quotes: Quotes): String =
    text.value.getOrElse(quotes.reflect.report.errorAndAbort(s"$what must be a string literal"))

  private def checkFormat(format: String, arguments: Int, what: String)(using quotes: Quotes): Unit = {
    val placeholders = formatPlaceholders(format)
    if (format.matches("(?s).*%(?!s).*")) quotes.reflect.report.errorAndAbort(s"$what '$format' may contain only %s placeholders")
    if (placeholders != arguments) quotes.reflect.report.errorAndAbort(
      s"$what '$format' has $placeholders placeholders, but $arguments arguments"
    )
  }

  private def checkNames(format: String, names: List[(String, String)], what: String)(using quotes: Quotes): Unit =
    names.distinct.groupBy(_._1).collectFirst { case (repeated, readers) if readers.size > 1 => repeated }.foreach { repeated =>
      quotes.reflect.report.errorAndAbort(
        s"$what '$format' reads the field $repeated in two different arguments; read different fields, because each names its placeholder"
      )
    }

  private def argumentList[T](arguments: Expr[Seq[T => String]])(using quotes: Quotes): List[Expr[T => String]] =
    arguments match {
      case Varargs(functions) => functions.toList
      case _                  => quotes.reflect.report.errorAndAbort("Pass the template arguments directly, not as a sequence")
    }

  private def argumentName[T](function: Expr[T => String])(using quotes: Quotes): Option[String] = {
    import quotes.reflect.*
    unwrapped(function.asTerm) match {
      case Lambda(List(parameter), body) => fieldOf(body, parameter.symbol)
      case _                             => None
    }
  }

  private def reader[T](function: Expr[T => String])(using quotes: Quotes): String = {
    import quotes.reflect.*
    unwrapped(function.asTerm) match {
      case Lambda(List(parameter), body) => body.show.replace(parameter.name, "_")
      case other                         => other.show
    }
  }

  private def unwrapped(using quotes: Quotes)(term: quotes.reflect.Term): quotes.reflect.Term = {
    import quotes.reflect.*
    term match {
      case Inlined(_, Nil, inner) => unwrapped(inner)
      case Typed(inner, _)        => unwrapped(inner)
      case Block(Nil, inner)      => unwrapped(inner)
      case other                  => other
    }
  }

  private def fieldOf(using quotes: Quotes)(term: quotes.reflect.Term, parameter: quotes.reflect.Symbol): Option[String] = {
    import quotes.reflect.*
    term match {
      case Select(qualifier: Ident, name) if qualifier.symbol == parameter => Option.when(isField(name))(name)
      case Select(qualifier, _)                                            => fieldOf(qualifier, parameter)
      case Apply(function, arguments)                                      =>
        fieldOf(function, parameter).orElse(arguments.collectFirst(Function.unlift(argument => fieldOf(argument, parameter))))
      case TypeApply(function, _)                                          => fieldOf(function, parameter)
      case Inlined(_, _, inner)                                            => fieldOf(inner, parameter)
      case Typed(inner, _)                                                 => fieldOf(inner, parameter)
      case _                                                               => None
    }
  }

  private def isField(name: String): Boolean = !conversions.contains(name) && !name.matches("_\\d+")

  private def definingVal(what: String)(using quotes: Quotes): quotes.reflect.Symbol = {
    import quotes.reflect.*
    List(Symbol.spliceOwner, Symbol.spliceOwner.owner)
      .find(owner => owner.isValDef && !owner.flags.is(Flags.Synthetic))
      .getOrElse(report.errorAndAbort(s"$what must be assigned directly to a val or lazy val, whose name becomes its key"))
  }

  private def words(name: String): String =
    name.stripPrefix("_").stripPrefix("$").split(wordBoundary).map(_.toLowerCase(java.util.Locale.ROOT)).mkString(".")
}
