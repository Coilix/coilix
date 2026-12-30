package dev.coilix.json

import dev.coilix.annotation.Discriminator
import dev.coilix.annotation.TypeName
import java.util.Locale
import scala.quoted.Quotes

/**
 * Names the cases of a sealed type for [[dev.coilix.json.JsonPlanner]]: by their classes or `@TypeName`, told apart by an
 * object with one field or by the field of `@Discriminator` on the trait, or by the values that the cases give a member of
 * the trait marked `@Discriminator`.
 */
private[json] object ChoicePlanner {

  /** The plan of the sealed type `tpe` with the planned `cases`; `keyPlan` plans the enum of a typed discriminator. */
  def choice(using
    quotes:  Quotes
  )(
    tpe:     quotes.reflect.TypeRepr,
    cases:   List[(quotes.reflect.Symbol, JsonPlan)],
    path:    String,
    keyPlan: quotes.reflect.TypeRepr => JsonPlan
  ): JsonPlan = {
    import quotes.reflect.*
    val symbol  = tpe.typeSymbol
    val marker  = TypeRepr.of[Discriminator].typeSymbol
    val members = (symbol.declaredMethods ++ symbol.declaredFields).filter(_.hasAnnotation(marker))
    val plan    = (symbol.getAnnotation(marker), members) match {
      case (Some(_), _ :: _)       => report.errorAndAbort(s"$path marks its discriminator twice: on the trait and on a member")
      case (_, _ :: _ :: _)        => report.errorAndAbort(s"$path marks more than one member with @Discriminator")
      case (Some(annotation), Nil) => fielded(tpe, cases, path, fieldOf(annotation, path))
      case (None, List(member))    => typed(tpe, cases, path, member, keyPlan)
      case (None, Nil)             => named(tpe, cases, path, ChoiceEncoding.Wrapped)
    }
    checkFields(plan, path)
    plan
  }

  private def fieldOf(using quotes: Quotes)(annotation: quotes.reflect.Term, path: String): String = {
    import quotes.reflect.*
    textsOf(annotation, "value").headOption.filter(_.nonEmpty).getOrElse(
      report.errorAndAbort(s"@Discriminator on $path must name the field, such as @Discriminator(\"type\")")
    )
  }

  private def fielded(using
    quotes: Quotes
  )(tpe: quotes.reflect.TypeRepr, cases: List[(quotes.reflect.Symbol, JsonPlan)], path: String, field: String): JsonPlan =
    named(tpe, cases, path, ChoiceEncoding.Field(field, None))

  private def named(using
    quotes:   Quotes
  )(
    tpe:      quotes.reflect.TypeRepr,
    cases:    List[(quotes.reflect.Symbol, JsonPlan)],
    path:     String,
    encoding: ChoiceEncoding
  ): JsonPlan = {
    val planned = cases.map((child, plan) => namedCase(child, plan))
    checkUnique(planned.flatMap(_.names), path)
    JsonPlan.Choice(tpe.asType, planned, encoding)
  }

  private def namedCase(using quotes: Quotes)(child: quotes.reflect.Symbol, plan: JsonPlan): JsonCase = {
    import quotes.reflect.*
    child.getAnnotation(TypeRepr.of[TypeName].typeSymbol) match {
      case Some(annotation) => JsonCase(textsOf(annotation, "value").mkString, textsOf(annotation, "aliases"), None, plan)
      case None             => JsonCase(nameOf(child), Nil, None, plan)
    }
  }

  private def typed(using
    quotes:  Quotes
  )(
    tpe:     quotes.reflect.TypeRepr,
    cases:   List[(quotes.reflect.Symbol, JsonPlan)],
    path:    String,
    member:  quotes.reflect.Symbol,
    keyPlan: quotes.reflect.TypeRepr => JsonPlan
  ): JsonPlan = {
    import quotes.reflect.*
    val key   = tpe.memberType(member).widenByName.dealias
    val field = member.getAnnotation(TypeRepr.of[Discriminator].typeSymbol).flatMap(textsOf(_, "value").headOption)
    val name  = field.filter(_.nonEmpty).getOrElse(member.name)
    checkTyped(cases, path)
    if (key =:= TypeRepr.of[String]) textKeyed(tpe, cases, path, member, name)
    else if (isPlainEnum(key)) enumKeyed(tpe, cases, path, member, key, ChoiceEncoding.Field(name, Some(keyPlan(key))))
    else report.errorAndAbort(s"The discriminator ${member.name} of $path must be a String or an enum without parameters")
  }

  private def checkTyped(using quotes: Quotes)(cases: List[(quotes.reflect.Symbol, JsonPlan)], path: String): Unit = {
    import quotes.reflect.*
    cases.collectFirst { case (child, _) if child.hasAnnotation(TypeRepr.of[TypeName].typeSymbol) => child }.foreach(child =>
      report.errorAndAbort(
        s"The case ${nameOf(child)} of $path has @TypeName, but the value of its discriminator already names it"
      )
    )
  }

  private def textKeyed(using
    quotes: Quotes
  )(
    tpe:    quotes.reflect.TypeRepr,
    cases:  List[(quotes.reflect.Symbol, JsonPlan)],
    path:   String,
    member: quotes.reflect.Symbol,
    field:  String
  ): JsonPlan = {
    import quotes.reflect.*
    val planned = cases.map { (child, plan) =>
      valueOf(child, member) match {
        case ConstantType(StringConstant(text)) => JsonCase(text, Nil, None, plan)
        case _                                  => report.errorAndAbort(unseenText(child, member, path))
      }
    }
    checkUnique(planned.map(_.name), path)
    JsonPlan.Choice(tpe.asType, planned, ChoiceEncoding.Field(field, None))
  }

  private def enumKeyed(using
    quotes:   Quotes
  )(
    tpe:      quotes.reflect.TypeRepr,
    cases:    List[(quotes.reflect.Symbol, JsonPlan)],
    path:     String,
    member:   quotes.reflect.Symbol,
    key:      quotes.reflect.TypeRepr,
    encoding: ChoiceEncoding
  ): JsonPlan = {
    import quotes.reflect.*
    val planned = cases.map { (child, plan) =>
      valueOf(child, member) match {
        case value: TermRef if value <:< key => JsonCase(value.termSymbol.name, Nil, Some(value.asType), plan)
        case _ => report.errorAndAbort(unseenCase(child, member, key, path))
      }
    }
    checkUnique(planned.map(_.name), path)
    JsonPlan.Choice(tpe.asType, planned, encoding)
  }

  private def valueOf(using
    quotes: Quotes
  )(child: quotes.reflect.Symbol, member: quotes.reflect.Symbol): quotes.reflect.TypeRepr = {
    import quotes.reflect.*
    val module = child.isClassDef && child.flags.is(Flags.Module)
    val owner  = if (child.isClassDef) child else child.moduleClass
    val caseOf = if (!child.isClassDef) child.termRef else if (module) child.companionModule.termRef else child.typeRef
    val own    = if (owner.exists) member.overridingSymbol(owner) else Symbol.noSymbol
    caseOf.memberType(if (own.exists) own else member).widenByName.dealias
  }

  private def unseenText(using quotes: Quotes)(child: quotes.reflect.Symbol, member: quotes.reflect.Symbol, path: String): String =
    List(
      s"The case ${nameOf(child)} of $path must give ${member.name} a text the compiler sees, such as",
      s"final val ${member.name} = \"${nameOf(child).toLowerCase(Locale.ROOT)}\""
    ).mkString(" ")

  private def unseenCase(using
    quotes: Quotes
  )(child: quotes.reflect.Symbol, member: quotes.reflect.Symbol, key: quotes.reflect.TypeRepr, path: String): String = {
    val enumName = key.typeSymbol.name
    List(
      s"The case ${nameOf(child)} of $path must give ${member.name} a case of $enumName in its type, such as",
      s"val ${member.name}: $enumName.${nameOf(child)}.type = $enumName.${nameOf(child)}"
    ).mkString(" ")
  }

  private def isPlainEnum(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr): Boolean = {
    import quotes.reflect.*
    val symbol = tpe.typeSymbol
    symbol.flags.is(Flags.Enum) && symbol.children.nonEmpty && symbol.children.forall(!_.isClassDef)
  }

  private def checkUnique(using quotes: Quotes)(names: List[String], path: String): Unit = {
    import quotes.reflect.*
    names.groupBy(identity).collectFirst { case (name, found) if found.size > 1 => name }.foreach(name =>
      report.errorAndAbort(s"More than one case of $path is named $name")
    )
  }

  private def checkFields(using quotes: Quotes)(plan: JsonPlan, path: String): Unit = {
    import quotes.reflect.*
    plan match {
      case JsonPlan.Choice(_, cases, ChoiceEncoding.Field(field, _)) =>
        cases.collectFirst { case JsonCase(name, _, _, JsonPlan.Record(_, fields, _)) if fields.exists(_._1 == field) => name }
          .foreach(name =>
            report.errorAndAbort(
              s"The case $name of $path has a field $field, which is also the discriminator; choose another name"
            )
          )
      case _                                                         => ()
    }
  }

  private def nameOf(using quotes: Quotes)(child: quotes.reflect.Symbol): String =
    child.name.stripSuffix("$")

  private def textsOf(using quotes: Quotes)(annotation: quotes.reflect.Term, name: String): List[String] = {
    import quotes.reflect.*
    annotation match {
      case Apply(_, arguments) => arguments.zipWithIndex.flatMap((argument, index) => argumentTexts(argument, index, name))
      case _                   => Nil
    }
  }

  private def argumentTexts(using quotes: Quotes)(argument: quotes.reflect.Term, index: Int, name: String): List[String] = {
    import quotes.reflect.*
    argument match {
      case NamedArg(argumentName, value) if argumentName == name => literals(value)
      case NamedArg(_, _)                                        => Nil
      case value if index == 0 && name == "value"                => literals(value)
      case _                                                     => Nil
    }
  }

  private def literals(using quotes: Quotes)(term: quotes.reflect.Term): List[String] = {
    import quotes.reflect.*
    val collector = new TreeAccumulator[List[String]] {
      override def foldTree(found: List[String], tree: Tree)(owner: Symbol): List[String] =
        tree match {
          case Literal(StringConstant(text)) => found :+ text
          case other                         => foldOverTree(found, other)(owner)
        }
    }
    collector.foldTree(Nil, term)(Symbol.spliceOwner)
  }
}
