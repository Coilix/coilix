package dev.coilix.json

import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.annotation.ValueType
import dev.coilix.common.edit.EditOption
import dev.coilix.config.valuetype.Secret
import io.circe.Decoder
import io.circe.Encoder
import scala.quoted.Expr
import scala.quoted.Quotes
import scala.quoted.Type

/**
 * Reads how a type is written or read as JSON into a [[dev.coilix.json.JsonPlan]]: containers and edits by their shape,
 * types with their own encoder or decoder by it, then value types and enums without parameters by their annotations and
 * cases. Only the derived type itself is planned as a case class or a sealed type; other types need their own handle.
 */
private[json] object JsonPlanner {

  /** The plan of the type `A` that a handle is derived for. */
  def root[A: Type](direction: JsonDirection)(using quotes: Quotes): JsonPlan = {
    import quotes.reflect.*
    val tpe = TypeRepr.of[A]
    rootOf(tpe, direction, tpe.typeSymbol.name)
  }

  private def rootOf(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr, direction: JsonDirection, path: String): JsonPlan = {
    import quotes.reflect.*
    checkSecret(tpe, direction, path)
    valueOf(tpe, tpe, direction, path)
      .orElse(namedOf(tpe))
      .orElse(recordOf(tpe, tpe, direction, path))
      .orElse(choiceOf(tpe, direction, path))
      .getOrElse(
        report.errorAndAbort(
          s"${tpe.show} cannot derive a JSON handle: it must be a case class, a sealed trait, an enum or a @ValueType"
        )
      )
  }

  private def planOf(using
    quotes:    Quotes
  )(
    root:      quotes.reflect.TypeRepr,
    tpe:       quotes.reflect.TypeRepr,
    direction: JsonDirection,
    path:      String
  ): JsonPlan = {
    import quotes.reflect.*
    tpe.asType match {
      case '[EditOption[a]]  => JsonPlan.Edit(tpe.asType, planOf(root, TypeRepr.of[a], direction, path))
      case '[Option[a]]      => JsonPlan.Optional(tpe.asType, planOf(root, TypeRepr.of[a], direction, path))
      case '[List[a]]        => JsonPlan.Many(tpe.asType, planOf(root, TypeRepr.of[a], direction, s"$path[]"))
      case '[Vector[a]]      => JsonPlan.Many(tpe.asType, planOf(root, TypeRepr.of[a], direction, s"$path[]"))
      case '[Set[a]]         => JsonPlan.Many(tpe.asType, planOf(root, TypeRepr.of[a], direction, s"$path[]"))
      case '[Seq[a]]         => JsonPlan.Many(tpe.asType, planOf(root, TypeRepr.of[a], direction, s"$path[]"))
      case '[Map[String, a]] => JsonPlan.Keyed(tpe.asType, planOf(root, TypeRepr.of[a], direction, s"$path{}"))
      case _ if tpe =:= root => JsonPlan.Recursive(tpe.asType)
      case _                 => leafOf(root, tpe, direction, path)
    }
  }

  private def leafOf(using
    quotes:    Quotes
  )(
    root:      quotes.reflect.TypeRepr,
    tpe:       quotes.reflect.TypeRepr,
    direction: JsonDirection,
    path:      String
  ): JsonPlan = {
    import quotes.reflect.*
    checkSecret(tpe, direction, path)
    existingOf(tpe, direction)
      .orElse(valueOf(root, tpe, direction, path))
      .orElse(namedOf(tpe))
      .getOrElse(report.errorAndAbort(missing(tpe, direction, path)))
  }

  private def existingOf(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr, direction: JsonDirection): Option[JsonPlan] =
    tpe.asType match {
      case '[t] =>
        val found = direction match {
          case JsonDirection.Encoding => Expr.summon[Encoder[t]].isDefined
          case JsonDirection.Decoding => Expr.summon[Decoder[t]].isDefined
        }
        Option.when(found)(JsonPlan.Existing(tpe.asType))
    }

  private def valueOf(using
    quotes:    Quotes
  )(
    root:      quotes.reflect.TypeRepr,
    tpe:       quotes.reflect.TypeRepr,
    direction: JsonDirection,
    path:      String
  ): Option[JsonPlan] = {
    import quotes.reflect.*
    Option.when(tpe.typeSymbol.hasAnnotation(TypeRepr.of[ValueType].typeSymbol))(valuePlan(root, tpe, direction, path))
  }

  private def valuePlan(using
    quotes:    Quotes
  )(
    root:      quotes.reflect.TypeRepr,
    tpe:       quotes.reflect.TypeRepr,
    direction: JsonDirection,
    path:      String
  ): JsonPlan = {
    import quotes.reflect.*
    tpe.typeSymbol.primaryConstructor.paramSymss.flatten.filterNot(_.isTypeParam) match {
      case List(parameter) =>
        val inner = tpe.memberType(tpe.typeSymbol.fieldMember(parameter.name))
        JsonPlan.Value(tpe.asType, parameter.name, planOf(root, inner, direction, path))
      case _               =>
        report.errorAndAbort(s"@ValueType ${tpe.show} at $path must have one constructor parameter")
    }
  }

  private def namedOf(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr): Option[JsonPlan] = {
    import quotes.reflect.*
    val symbol    = tpe.typeSymbol
    val annotated = symbol.hasAnnotation(TypeRepr.of[Enumerated].typeSymbol)
    val other     = TypeRepr.of[EnumOther].typeSymbol
    val cases     = symbol.children.filterNot(child => annotated && child.isClassDef && child.hasAnnotation(other))
    Option.when(symbol.flags.is(Flags.Enum) && cases.nonEmpty && cases.forall(!_.isClassDef))(
      JsonPlan.Named(tpe.asType, annotated, cases.map(_.name))
    )
  }

  private def recordOf(using
    quotes:    Quotes
  )(
    root:      quotes.reflect.TypeRepr,
    tpe:       quotes.reflect.TypeRepr,
    direction: JsonDirection,
    path:      String
  ): Option[JsonPlan] = {
    import quotes.reflect.*
    val symbol = tpe.typeSymbol
    Option.when(symbol.isClassDef && symbol.flags.is(Flags.Case) && !symbol.flags.is(Flags.Module))(
      JsonPlan.Record(
        tpe.asType,
        symbol.caseFields.map(field => field.name -> planOf(root, tpe.memberType(field), direction, s"$path.${field.name}"))
      )
    )
  }

  private def choiceOf(using
    quotes:    Quotes
  )(
    tpe:       quotes.reflect.TypeRepr,
    direction: JsonDirection,
    path:      String
  ): Option[JsonPlan] = {
    import quotes.reflect.*
    val symbol = tpe.typeSymbol
    val closed = symbol.flags.is(Flags.Sealed) || symbol.flags.is(Flags.Enum)
    Option.when(closed && symbol.children.nonEmpty)(
      JsonPlan.Choice(tpe.asType, symbol.children.map(child => caseOf(tpe, child, direction, path)))
    )
  }

  private def caseOf(using
    quotes:    Quotes
  )(
    root:      quotes.reflect.TypeRepr,
    child:     quotes.reflect.Symbol,
    direction: JsonDirection,
    path:      String
  ): (String, JsonPlan) = {
    import quotes.reflect.*
    val name = child.name.stripSuffix("$")
    if (!child.isClassDef) name -> JsonPlan.Singleton(child.termRef.asType)
    else if (child.flags.is(Flags.Module)) name -> JsonPlan.Singleton(child.companionModule.termRef.asType)
    else name                                   -> caseRecord(root, child.typeRef, direction, s"$path.$name")
  }

  private def caseRecord(using
    quotes:    Quotes
  )(
    root:      quotes.reflect.TypeRepr,
    tpe:       quotes.reflect.TypeRepr,
    direction: JsonDirection,
    path:      String
  ): JsonPlan = {
    import quotes.reflect.*
    checkSecret(tpe, direction, path)
    recordOf(root, tpe, direction, path).getOrElse(
      report.errorAndAbort(s"The case ${tpe.show} at $path must be a case class or a case object to be written as JSON")
    )
  }

  private def checkSecret(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr, direction: JsonDirection, path: String): Unit = {
    import quotes.reflect.*
    if (direction == JsonDirection.Encoding && tpe <:< TypeRepr.of[Secret]) {
      report.errorAndAbort(
        s"$path is a Secret, which is never written as JSON: remove the field from the written type, or answer with " +
          "a separate type without it, and keep a DecoderObject for reading"
      )
    }
  }

  private def missing(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr, direction: JsonDirection, path: String): String = {
    import quotes.reflect.*
    val (codec, handles) = direction match {
      case JsonDirection.Encoding => ("Encoder", "derives EncoderObject or derives JsonObject")
      case JsonDirection.Decoding => ("Decoder", "derives DecoderObject or derives JsonObject")
    }
    s"$path of type ${tpe.show} has no circe $codec: give the type a handle with `$handles`, or make it a @ValueType"
  }
}
