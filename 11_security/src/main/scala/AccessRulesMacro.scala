package dev.coilix.security

import scala.quoted.Expr
import scala.quoted.Quotes
import scala.quoted.Type
import scala.quoted.Varargs

/** Reads the access annotations of a type and its methods into [[dev.coilix.security.AccessRule]] values. */
private[security] object AccessRulesMacro {

  def rulesOf[T: Type](using quotes: Quotes): Expr[Map[String, AccessRule]] = {
    import quotes.reflect.*
    val owner   = TypeRepr.of[T].typeSymbol
    val ofType  = annotationsOf(owner)
    val entries = owner.declaredMethods.map(method => Expr.ofTuple(Expr(method.name), ruleOf(ofType, annotationsOf(method))))
    '{ Map(${ Varargs(entries) }*) }
  }

  def typeRuleOf[T: Type](using quotes: Quotes): Expr[AccessRule] = {
    import quotes.reflect.*
    ruleOf(AccessAnnotations.empty, annotationsOf(TypeRepr.of[T].typeSymbol))
  }

  private def ruleOf(using Quotes)(ofType: AccessAnnotations, ofMethod: AccessAnnotations): Expr[AccessRule] = {
    val roles       = ofMethod.roles.orElse(ofType.roles).getOrElse(Nil)
    val permissions = ofMethod.permissions.orElse(ofType.permissions).getOrElse(Nil)
    val public      = ofMethod.public || (ofType.public && ofMethod.roles.isEmpty && ofMethod.permissions.isEmpty)
    '{ AccessRule(${ Expr(public) }, Set(${ Varargs(roles) }*), Set(${ Varargs(permissions) }*)) }
  }

  private def annotationsOf(using quotes: Quotes)(symbol: quotes.reflect.Symbol): AccessAnnotations = {
    import quotes.reflect.*
    symbol.annotations.foldLeft(AccessAnnotations.empty) { (found, annotation) =>
      annotation.tpe match {
        case tpe if tpe <:< TypeRepr.of[Public]       => found.copy(public = true)
        case tpe if tpe <:< TypeRepr.of[RolesAllowed] => found.copy(roles = Some(argumentsOf(annotation).map(_.asExprOf[Role])))
        case tpe if tpe <:< TypeRepr.of[Requires]     =>
          found.copy(permissions = Some(argumentsOf(annotation).map(_.asExprOf[Permission])))
        case _                                        => found
      }
    }
  }

  private def argumentsOf(using quotes: Quotes)(annotation: quotes.reflect.Term): List[quotes.reflect.Term] = {
    import quotes.reflect.*
    annotation match {
      case Apply(_, arguments) => arguments.flatMap(spread)
      case _                   => Nil
    }
  }

  private def spread(using quotes: Quotes)(argument: quotes.reflect.Term): List[quotes.reflect.Term] = {
    import quotes.reflect.*
    argument match {
      case Typed(Repeated(elements, _), _) => elements
      case Repeated(elements, _)           => elements
      case Typed(inner, _)                 => spread(inner)
      case NamedArg(_, inner)              => spread(inner)
      case single                          => List(single)
    }
  }
}
