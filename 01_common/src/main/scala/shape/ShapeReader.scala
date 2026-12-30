package dev.coilix.common
package shape

import scala.quoted.Expr
import scala.quoted.Quotes
import scala.quoted.Type

/**
 * Reads the description of a [[dev.coilix.common.shape.Shape]] at compile time, for the macros of the handles that write a
 * type. It reads the calls as they are written, from `Shape[A]` on, checks that each selector chooses a constructor field of
 * `A` directly, such as `_.internalId`, and that names and the field of a discriminator are literal texts. Any other form,
 * such as a shape kept in a `val`, is a compile error at its position.
 */
object ShapeReader {

  /** The description of `shape`, a shape of `A` written as calls on `Shape[A]`. */
  def read[A: Type](shape: Expr[Shape[A]])(using quotes: Quotes): ShapeDescription = {
    import quotes.reflect.*
    val fields = TypeRepr.of[A].typeSymbol.caseFields.map(_.name)
    callsOf(shape.asTerm).foldLeft(ShapeDescription())((description, call) => applied(description, call._1, call._2, fields))
  }

  private def callsOf(using quotes: Quotes)(term: quotes.reflect.Term): List[(String, List[quotes.reflect.Term])] = {
    import quotes.reflect.*
    stripped(term) match {
      case Apply(function, arguments) => callOf(function, arguments.map(unnamed))
      case start if isStart(start)    => Nil
      case other                      => report.errorAndAbort(unreadable, other.pos)
    }
  }

  private def callOf(using
    quotes: Quotes
  )(function: quotes.reflect.Term, arguments: List[quotes.reflect.Term]): List[(String, List[quotes.reflect.Term])] = {
    import quotes.reflect.*
    stripped(function) match {
      case TypeApply(inner, _)                                  => callOf(inner, arguments)
      case Select(previous, name) if previous.tpe <:< shapeType => callsOf(previous) :+ (name -> arguments)
      case other                                                => report.errorAndAbort(unreadable, other.pos)
    }
  }

  private def isStart(using quotes: Quotes)(term: quotes.reflect.Term): Boolean = {
    import quotes.reflect.*
    term match {
      case TypeApply(Select(owner, "apply"), _) => owner.tpe <:< TypeRepr.of[Shape.type]
      case _                                    => false
    }
  }

  private def applied(using
    quotes:      Quotes
  )(
    description: ShapeDescription,
    method:      String,
    arguments:   List[quotes.reflect.Term],
    fields:      List[String]
  ): ShapeDescription = {
    import quotes.reflect.*
    (method, arguments) match {
      case ("removeField", List(field))         => removing(description, selected(field, fields), None)
      case ("removeField", List(field, readAs)) => removing(description, selected(field, fields), Some(readAs.asExpr))
      case ("renameField", List(field, name))   => renaming(description, selected(field, fields), literal(name))
      case ("addField", List(name, value))      => adding(description, literal(name), value)
      case ("beforeEncode", List(change))       => description.copy(beforeEncode = description.beforeEncode :+ change.asExpr)
      case ("afterDecode", List(change))        => description.copy(afterDecode = description.afterDecode :+ change.asExpr)
      case (other, _)                           => report.errorAndAbort(s"Shape has no step $other that a macro can read")
    }
  }

  private def removing(using
    quotes: Quotes
  )(description: ShapeDescription, field: String, readAs: Option[Expr[Any]]): ShapeDescription = {
    import quotes.reflect.*
    if (description.removal(field).isDefined || description.renamed.contains(field)) {
      report.errorAndAbort(s"The field $field is already removed or renamed by this shape")
    }
    description.copy(removed = description.removed :+ RemovedField(field, readAs))
  }

  private def renaming(using quotes: Quotes)(description: ShapeDescription, field: String, name: String): ShapeDescription = {
    import quotes.reflect.*
    if (description.removal(field).isDefined || description.renamed.contains(field)) {
      report.errorAndAbort(s"The field $field is already removed or renamed by this shape")
    }
    description.copy(renamed = description.renamed.updated(field, name))
  }

  private def adding(using
    quotes: Quotes
  )(description: ShapeDescription, name: String, value: quotes.reflect.Term): ShapeDescription = {
    import quotes.reflect.*
    val valueType =
      value.tpe.widen.dealias.typeArgs.lastOption.getOrElse(report.errorAndAbort("addField needs a function", value.pos))
    description.copy(added = description.added :+ AddedField(name, value.asExpr, valueType.asType))
  }

  private def selected(using quotes: Quotes)(term: quotes.reflect.Term, fields: List[String]): String = {
    import quotes.reflect.*
    val field = stripped(term) match {
      case Lambda(List(parameter), body) => fieldOf(parameter.name, body)
      case _                             => None
    }
    field.filter(fields.contains).getOrElse(
      report.errorAndAbort(s"Choose a constructor field directly, such as _.${fields.headOption.getOrElse("field")}", term.pos)
    )
  }

  private def fieldOf(using quotes: Quotes)(parameter: String, body: quotes.reflect.Term): Option[String] = {
    import quotes.reflect.*
    stripped(body) match {
      case Select(Ident(owner), name) if owner == parameter => Some(name)
      case _                                                => None
    }
  }

  private def literal(using quotes: Quotes)(term: quotes.reflect.Term): String = {
    import quotes.reflect.*
    stripped(term) match {
      case Literal(StringConstant(text)) => text
      case other                         => report.errorAndAbort("The name must be a literal text", other.pos)
    }
  }

  private def unnamed(using quotes: Quotes)(term: quotes.reflect.Term): quotes.reflect.Term = {
    import quotes.reflect.*
    term match {
      case NamedArg(_, value) => value
      case other              => other
    }
  }

  private def stripped(using quotes: Quotes)(term: quotes.reflect.Term): quotes.reflect.Term = {
    import quotes.reflect.*
    term match {
      case Inlined(_, Nil, inner) => stripped(inner)
      case Typed(inner, _)        => stripped(inner)
      case Block(Nil, inner)      => stripped(inner)
      case other                  => other
    }
  }

  private def shapeType(using quotes: Quotes): quotes.reflect.TypeRepr = {
    import quotes.reflect.*
    TypeRepr.of[Shape[?]]
  }

  private val unreadable: String =
    List(
      "Describe the shape where it is used, as calls on Shape[A] such as Shape[A].removeField(_.field); a shape kept in a val",
      "or built by other code cannot be read at compile time"
    ).mkString(" ")
}
