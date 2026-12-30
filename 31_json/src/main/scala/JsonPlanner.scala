package dev.coilix.json

import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.annotation.ValueType
import dev.coilix.common.edit.EditOption
import dev.coilix.common.shape.ShapeDescription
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

  /** The plan of the type `A` that a handle is derived for, changed by `shape`. */
  def root[A: Type](direction: JsonDirection, shape: ShapeDescription = ShapeDescription())(using quotes: Quotes): JsonPlan = {
    import quotes.reflect.*
    val tpe = TypeRepr.of[A]
    rootOf(tpe, direction, tpe.typeSymbol.name, shape)
  }

  private def rootOf(using
    quotes: Quotes
  )(tpe: quotes.reflect.TypeRepr, direction: JsonDirection, path: String, shape: ShapeDescription): JsonPlan = {
    import quotes.reflect.*
    checkSecret(tpe, direction, path)
    valueOf(tpe, tpe, direction, path)
      .orElse(namedOf(tpe))
      .map(unshaped(_, shape, path))
      .orElse(recordOf(tpe, tpe, direction, path, shape))
      .orElse(choiceOf(tpe, direction, path).map(sealedUnshaped(_, shape, path)))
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
    path:      String,
    shape:     ShapeDescription = ShapeDescription()
  ): Option[JsonPlan] = {
    import quotes.reflect.*
    val symbol = tpe.typeSymbol
    Option.when(symbol.isClassDef && symbol.flags.is(Flags.Case) && !symbol.flags.is(Flags.Module)) {
      val fields = symbol.caseFields.map(field => field.name -> fieldPlan(root, tpe, field, direction, path, shape))
      checkRecord(tpe, fields, direction, path, shape)
      JsonPlan.Record(tpe.asType, fields, shape)
    }
  }

  private def fieldPlan(using
    quotes:    Quotes
  )(
    root:      quotes.reflect.TypeRepr,
    owner:     quotes.reflect.TypeRepr,
    field:     quotes.reflect.Symbol,
    direction: JsonDirection,
    path:      String,
    shape:     ShapeDescription
  ): JsonPlan = {
    val tpe = owner.memberType(field)
    if (shape.removal(field.name).isDefined) JsonPlan.Omitted(tpe.asType) else planOf(root, tpe, direction, s"$path.${field.name}")
  }

  private def checkRecord(using
    quotes:    Quotes
  )(
    tpe:       quotes.reflect.TypeRepr,
    fields:    List[(String, JsonPlan)],
    direction: JsonDirection,
    path:      String,
    shape:     ShapeDescription
  ): Unit = {
    import quotes.reflect.*
    val written  = fields.filterNot(field => shape.removal(field._1).isDefined).map(field => shape.writtenName(field._1)) ++
      shape.added.map(_.name)
    val repeated = written.diff(written.distinct).distinct
    if (repeated.nonEmpty) report.errorAndAbort(s"$path would write the field ${repeated.mkString(", ")} more than once")
    if (direction == JsonDirection.Decoding)
      fields.zipWithIndex.foreach((field, index) => checkReadable(tpe, field, index, path, shape))
  }

  private def checkReadable(using
    quotes: Quotes
  )(tpe: quotes.reflect.TypeRepr, field: (String, JsonPlan), index: Int, path: String, shape: ShapeDescription): Unit = {
    import quotes.reflect.*
    val (name, plan) = field
    val filled       = shape.removal(name).forall(_.readAs.isDefined) || isEmptiable(plan) || hasDefault(tpe, index)
    if (!filled) {
      report.errorAndAbort(
        List(
          s"$path.$name is removed from the JSON of a type that is also read, so reading cannot fill it: give the field a",
          s"default value, make it an Option or an EditOption, or write removeField(_.$name, readAs = ...)"
        ).mkString(" ")
      )
    }
  }

  private def isEmptiable(using quotes: Quotes)(plan: JsonPlan): Boolean =
    plan.tpe match {
      case '[Option[?]]     => true
      case '[EditOption[?]] => true
      case _                => false
    }

  private def hasDefault(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr, index: Int): Boolean =
    tpe.typeSymbol.companionModule.declaredMethod(s"$$lessinit$$greater$$default$$${index + 1}").nonEmpty

  private def unshaped(using quotes: Quotes)(plan: JsonPlan, shape: ShapeDescription, path: String): JsonPlan = {
    import quotes.reflect.*
    if (shape.changesFields) {
      report.errorAndAbort(s"$path is written as a single value: a shape applies to case classes")
    }
    plan
  }

  private def sealedUnshaped(using quotes: Quotes)(plan: JsonPlan, shape: ShapeDescription, path: String): JsonPlan = {
    import quotes.reflect.*
    if (shape.changesFields) {
      report.errorAndAbort(
        s"$path is a sealed type: a shape applies to case classes, and @Discriminator and @TypeName name the cases"
      )
    }
    plan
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
      ChoicePlanner.choice(
        tpe,
        symbol.children.map(child => child -> caseOf(tpe, child, direction, path)),
        path,
        key => planOf(tpe, key, direction, s"$path.discriminator")
      )
    )
  }

  private def caseOf(using
    quotes:    Quotes
  )(
    root:      quotes.reflect.TypeRepr,
    child:     quotes.reflect.Symbol,
    direction: JsonDirection,
    path:      String
  ): JsonPlan = {
    import quotes.reflect.*
    if (!child.isClassDef) JsonPlan.Singleton(child.termRef.asType)
    else if (child.flags.is(Flags.Module)) JsonPlan.Singleton(child.companionModule.termRef.asType)
    else caseRecord(root, child.typeRef, direction, s"$path.${child.name}")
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
        List(
          s"$path is a Secret, which is never written as JSON: remove the field from the written type, or answer with",
          "a separate type without it, and keep a DecoderObject for reading"
        ).mkString(" ")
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
