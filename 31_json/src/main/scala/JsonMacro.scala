package dev.coilix.json

import dev.coilix.common.edit.EditOption
import dev.coilix.common.shape.AddedField
import dev.coilix.common.shape.Shape
import dev.coilix.common.shape.ShapeDescription
import dev.coilix.common.shape.ShapeReader
import io.circe.ACursor
import io.circe.Decoder
import io.circe.DecodingFailure
import io.circe.Encoder
import io.circe.HCursor
import io.circe.Json
import io.circe.KeyDecoder
import io.circe.KeyEncoder
import scala.quoted.Expr
import scala.quoted.Quotes
import scala.quoted.Type
import scala.reflect.ClassTag
import scala.reflect.TypeTest

/**
 * Derives the JSON handles: [[dev.coilix.json.JsonPlanner]] first reads the type into a [[dev.coilix.json.JsonPlan]] of plain
 * data, then this object generates the encoder and decoder from the plan, so the derived code has no reflection.
 */
private[json] object JsonMacro {

  def encoderObject[A: Type](using Quotes): Expr[EncoderObject[A]] =
    encoderWith[A](ShapeDescription())

  def shapedEncoderObject[A: Type](shape: Expr[Shape[A]])(using Quotes): Expr[EncoderObject[A]] =
    encoderWith[A](ShapeReader.read(shape))

  def decoderObject[A: Type](using Quotes): Expr[DecoderObject[A]] =
    decoderWith[A](ShapeDescription())

  def shapedDecoderObject[A: Type](shape: Expr[Shape[A]])(using Quotes): Expr[DecoderObject[A]] =
    decoderWith[A](ShapeReader.read(shape))

  def jsonObject[A: Type](using Quotes): Expr[JsonObject[A]] =
    jsonWith[A](ShapeDescription())

  def shapedJsonObject[A: Type](shape: Expr[Shape[A]])(using Quotes): Expr[JsonObject[A]] =
    jsonWith[A](ShapeReader.read(shape))

  private def encoderWith[A: Type](shape: ShapeDescription)(using Quotes): Expr[EncoderObject[A]] = {
    val plan = JsonPlanner.root[A](JsonDirection.Encoding, shape)
    '{
      lazy val self: EncoderObject[A] = EncoderObject.instance[A](${ encoderOf[A](plan, 'self) })
      self
    }
  }

  private def decoderWith[A: Type](shape: ShapeDescription)(using Quotes): Expr[DecoderObject[A]] = {
    val plan = JsonPlanner.root[A](JsonDirection.Decoding, shape)
    '{
      lazy val self: DecoderObject[A] = DecoderObject.instance[A](${ decoderOf[A](plan, 'self) })
      self
    }
  }

  private def jsonWith[A: Type](shape: ShapeDescription)(using Quotes): Expr[JsonObject[A]] = {
    val writing = JsonPlanner.root[A](JsonDirection.Encoding, shape)
    val reading = JsonPlanner.root[A](JsonDirection.Decoding, shape)
    '{
      lazy val self: JsonObject[A] = JsonObject.instance[A](${ encoderOf[A](writing, 'self) }, ${ decoderOf[A](reading, 'self) })
      self
    }
  }

  private def encoderOf[T: Type](plan: JsonPlan, self: Expr[Any])(using quotes: Quotes): Expr[Encoder[T]] =
    plan match {
      case JsonPlan.Existing(_)                => summoned[Encoder[T]]
      case JsonPlan.Recursive(_)               => self.asExprOf[Encoder[T]]
      case JsonPlan.Value(_, field, inner)     => valueEncoder[T](field, inner, self)
      case JsonPlan.Named(_, annotated, cases) => '{ JsonCodecs.enumEncoder[T](${ definitionOf[T](annotated, cases) }) }
      case JsonPlan.Optional(_, inner)         => wrappedEncoder[T](inner, self)
      case JsonPlan.Many(_, inner)             => wrappedEncoder[T](inner, self)
      case JsonPlan.Keyed(_, inner)            => wrappedEncoder[T](inner, self)
      case JsonPlan.Edit(_, inner)             => wrappedEncoder[T](inner, self)
      case JsonPlan.Record(_, fields, shape)   => shapedEncoder[T](recordEncoder[T](fields, shape, self), shape)
      case JsonPlan.Omitted(_)                 => omitted(plan)
      case JsonPlan.Choice(_, cases, encoding) => choiceEncoder[T](cases, encoding, self)
      case JsonPlan.Singleton(_)               => '{ JsonCodecs.emptyEncoder[T] }
    }

  private def decoderOf[T: Type](plan: JsonPlan, self: Expr[Any])(using quotes: Quotes): Expr[Decoder[T]] =
    plan match {
      case JsonPlan.Existing(_)                => summoned[Decoder[T]]
      case JsonPlan.Recursive(_)               => self.asExprOf[Decoder[T]]
      case JsonPlan.Value(_, field, inner)     => valueDecoder[T](inner, self)
      case JsonPlan.Named(_, annotated, cases) =>
        '{ JsonCodecs.enumDecoder[T](${ definitionOf[T](annotated, cases) })(using ${ summoned[ClassTag[T]] }) }
      case JsonPlan.Optional(_, inner)         => wrappedDecoder[T](inner, self)
      case JsonPlan.Many(_, inner)             => wrappedDecoder[T](inner, self)
      case JsonPlan.Keyed(_, inner)            => wrappedDecoder[T](inner, self)
      case JsonPlan.Edit(_, inner)             => wrappedDecoder[T](inner, self)
      case JsonPlan.Record(_, fields, shape)   => shapedDecoder[T](recordDecoder[T](fields, shape, self), shape)
      case JsonPlan.Omitted(_)                 => omitted(plan)
      case JsonPlan.Choice(_, cases, encoding) => choiceDecoder[T](cases, encoding, self)
      case JsonPlan.Singleton(single)          => '{ Decoder.const[T](${ singletonOf[T](single) }) }
    }

  private def wrappedEncoder[T: Type](inner: JsonPlan, self: Expr[Any])(using quotes: Quotes): Expr[Encoder[T]] = {
    import quotes.reflect.*
    inner.tpe match {
      case '[i] =>
        val element = encoderOf[i](inner, self)
        val wrapping: Expr[Encoder[?]] = Type.of[T] match {
          case '[dev.coilix.common.edit.EditOption[`i`]] => '{ JsonCodecs.editEncoder[i]($element) }
          case '[Option[`i`]]                            => '{ Encoder.encodeOption[i](using $element) }
          case '[List[`i`]]                              => '{ Encoder.encodeList[i](using $element) }
          case '[Vector[`i`]]                            => '{ Encoder.encodeVector[i](using $element) }
          case '[Set[`i`]]                               => '{ Encoder.encodeSet[i](using $element) }
          case '[Seq[`i`]]                               => '{ Encoder.encodeSeq[i](using $element) }
          case '[Map[String, `i`]]                       => '{ Encoder.encodeMap[String, i](using KeyEncoder.encodeKeyString, $element) }
          case _                                         => report.errorAndAbort(s"No JSON container for ${TypeRepr.of[T].show}")
        }
        wrapping.asExprOf[Encoder[T]]
    }
  }

  private def wrappedDecoder[T: Type](inner: JsonPlan, self: Expr[Any])(using quotes: Quotes): Expr[Decoder[T]] = {
    import quotes.reflect.*
    inner.tpe match {
      case '[i] =>
        val element = decoderOf[i](inner, self)
        val wrapping: Expr[Decoder[?]] = Type.of[T] match {
          case '[dev.coilix.common.edit.EditOption[`i`]] => '{ JsonCodecs.editDecoder[i]($element) }
          case '[Option[`i`]]                            => '{ Decoder.decodeOption[i](using $element) }
          case '[List[`i`]]                              => '{ Decoder.decodeList[i](using $element) }
          case '[Vector[`i`]]                            => '{ Decoder.decodeVector[i](using $element) }
          case '[Set[`i`]]                               => '{ Decoder.decodeSet[i](using $element) }
          case '[Seq[`i`]]                               => '{ Decoder.decodeSeq[i](using $element) }
          case '[Map[String, `i`]]                       => '{ Decoder.decodeMap[String, i](using KeyDecoder.decodeKeyString, $element) }
          case _                                         => report.errorAndAbort(s"No JSON container for ${TypeRepr.of[T].show}")
        }
        wrapping.asExprOf[Decoder[T]]
    }
  }

  private def valueEncoder[T: Type](field: String, inner: JsonPlan, self: Expr[Any])(using quotes: Quotes): Expr[Encoder[T]] = {
    import quotes.reflect.*
    inner.tpe match {
      case '[i] =>
        '{
          JsonCodecs.valueEncoder[T, i](
            ${ encoderOf[i](inner, self) },
            (value: T) => ${ Select.unique('value.asTerm, field).asExprOf[i] }
          )
        }
    }
  }

  private def valueDecoder[T: Type](inner: JsonPlan, self: Expr[Any])(using Quotes): Expr[Decoder[T]] =
    inner.tpe match {
      case '[i] => '{ JsonCodecs.valueDecoder[T, i](${ decoderOf[i](inner, self) }, (value: i) => ${ created[T](List('value)) }) }
    }

  private def recordEncoder[T: Type](fields: List[(String, JsonPlan)], shape: ShapeDescription, self: Expr[Any])(using
    Quotes
  ): Expr[Encoder[T]] = {
    val written = fields.filterNot(isOmitted)
    bound[Encoder[T]](written.map((_, plan) => encoderOfAny(plan, self)), Nil) { encoders =>
      '{ JsonCodecs.recordEncoder[T]((record: T) => ${ Expr.ofList(written.zip(encoders).map(fieldOf[T]('record, _, _, shape))) }) }
    }
  }

  private def fieldOf[T: Type](record: Expr[T], field: (String, JsonPlan), encoder: Expr[Any], shape: ShapeDescription)(using
    quotes: Quotes
  ): Expr[(String, Json)] = {
    import quotes.reflect.*
    field._2.tpe match {
      case '[f] =>
        val value = Select.unique(record.asTerm, field._1).asExprOf[f]
        '{ (${ Expr(shape.writtenName(field._1)) }, ${ encoder.asExprOf[Encoder[f]] }.apply($value)) }
    }
  }

  private def shapedEncoder[T: Type](base: Expr[Encoder[T]], shape: ShapeDescription)(using Quotes): Expr[Encoder[T]] =
    if (shape.beforeEncode.isEmpty && shape.added.isEmpty) base
    else
      '{
        JsonCodecs.shapedEncoder[T](
          $base,
          ${ Expr.ofList(shape.beforeEncode.map(_.asExprOf[T => T])) },
          ${ Expr.ofList(shape.added.map(addedOf[T])) }
        )
      }

  private def addedOf[T: Type](field: AddedField)(using quotes: Quotes): Expr[(String, T => Json)] = {
    import quotes.reflect.*
    field.valueType match {
      case '[v] =>
        val encoder = Expr
          .summon[Encoder[v]]
          .getOrElse(report.errorAndAbort(s"The added field ${field.name} of type ${TypeRepr.of[v].show} has no circe Encoder"))
        '{ (${ Expr(field.name) }, (value: T) => $encoder.apply(${ field.value.asExprOf[T => v] }(value))) }
    }
  }

  private def shapedDecoder[T: Type](base: Expr[Decoder[T]], shape: ShapeDescription)(using Quotes): Expr[Decoder[T]] =
    if (shape.afterDecode.isEmpty) base
    else '{ JsonCodecs.shapedDecoder[T]($base, ${ Expr.ofList(shape.afterDecode.map(_.asExprOf[T => T])) }) }

  private def recordDecoder[T: Type](fields: List[(String, JsonPlan)], shape: ShapeDescription, self: Expr[Any])(using
    Quotes
  ): Expr[Decoder[T]] = {
    val read = fields.filterNot(isOmitted)
    bound[Decoder[T]](read.map((_, plan) => decoderOfAny(plan, self)), Nil) { decoders =>
      val withDecoders = fieldsWithDecoders(fields, decoders)
      '{ JsonCodecs.recordDecoder[T]((cursor: HCursor) => ${ fieldsOf[T](withDecoders, Nil, 'cursor, shape) }) }
    }
  }

  private def fieldsWithDecoders(
    fields:   List[(String, JsonPlan)],
    decoders: List[Expr[Any]]
  ): List[(String, JsonPlan, Option[Expr[Any]])] =
    fields match {
      case Nil                                             => Nil
      case (name, plan) :: rest if isOmitted(name -> plan) => (name, plan, None) :: fieldsWithDecoders(rest, decoders)
      case (name, plan) :: rest                            =>
        (name, plan, decoders.headOption) :: fieldsWithDecoders(rest, decoders.drop(1))
    }

  private def isOmitted(field: (String, JsonPlan)): Boolean =
    field._2 match {
      case JsonPlan.Omitted(_) => true
      case _                   => false
    }

  private def fieldsOf[T: Type](
    remaining: List[(String, JsonPlan, Option[Expr[Any]])],
    values:    List[Expr[Any]],
    cursor:    Expr[HCursor],
    shape:     ShapeDescription
  )(using Quotes): Expr[Either[DecodingFailure, T]] =
    remaining match {
      case Nil                                 => '{ Right[DecodingFailure, T](${ created[T](values.reverse) }) }
      case (name, plan, Some(decoder)) :: rest => nextField[T](name, plan, decoder, rest, values, cursor, shape)
      case (name, plan, None) :: rest          => filledField[T](name, plan, rest, values, cursor, shape)
    }

  private def nextField[T: Type](
    name:      String,
    plan:      JsonPlan,
    decoder:   Expr[Any],
    remaining: List[(String, JsonPlan, Option[Expr[Any]])],
    values:    List[Expr[Any]],
    cursor:    Expr[HCursor],
    shape:     ShapeDescription
  )(using Quotes): Expr[Either[DecodingFailure, T]] =
    plan.tpe match {
      case '[f] =>
        val read = defaultOf[T](values.length).fold('{ (field: ACursor) => ${ decoder.asExprOf[Decoder[f]] }.tryDecode(field) }) {
          default =>
            '{ (field: ACursor) =>
              if (field.failed) Right[DecodingFailure, f](${ default.asExprOf[f] })
              else ${ decoder.asExprOf[Decoder[f]] }.tryDecode(field)
            }
        }
        '{
          $read($cursor.downField(${ Expr(shape.writtenName(name)) })).flatMap((value: f) =>
            ${ fieldsOf[T](remaining, 'value :: values, cursor, shape) }
          )
        }
    }

  private def filledField[T: Type](
    name:      String,
    plan:      JsonPlan,
    remaining: List[(String, JsonPlan, Option[Expr[Any]])],
    values:    List[Expr[Any]],
    cursor:    Expr[HCursor],
    shape:     ShapeDescription
  )(using quotes: Quotes): Expr[Either[DecodingFailure, T]] = {
    import quotes.reflect.*
    plan.tpe match {
      case '[f] =>
        val filling = shape
          .removal(name)
          .flatMap(_.readAs)
          .orElse(defaultOf[T](values.length))
          .getOrElse(emptyOf[f])
          .asExprOf[f]
        '{
          val value: f = $filling
          ${ fieldsOf[T](remaining, 'value :: values, cursor, shape) }
        }
    }
  }

  private def emptyOf[F: Type](using quotes: Quotes): Expr[Any] = {
    import quotes.reflect.*
    Type.of[F] match {
      case '[Option[?]]     => '{ None }
      case '[EditOption[?]] => '{ EditOption.NoEdit }
      case _                => report.errorAndAbort(s"No value to read a removed field of type ${TypeRepr.of[F].show}")
    }
  }

  private def omitted[C: Type](plan: JsonPlan)(using quotes: Quotes): Expr[C] = {
    import quotes.reflect.*
    report.errorAndAbort(s"A removed field of type ${plan.tpe match { case '[t] => TypeRepr.of[t].show }} has no codec")
  }

  private def defaultOf[T: Type](index: Int)(using quotes: Quotes): Option[Expr[Any]] = {
    import quotes.reflect.*
    val tpe       = TypeRepr.of[T]
    val companion = tpe.typeSymbol.companionModule
    companion.declaredMethod(s"$$lessinit$$greater$$default$$${index + 1}").headOption.map { method =>
      val selected = Ref(companion).select(method)
      (tpe match {
        case AppliedType(_, types) => selected.appliedToTypes(types)
        case _                     => selected
      }).asExpr
    }
  }

  private def choiceEncoder[T: Type](cases: List[JsonCase], encoding: ChoiceEncoding, self: Expr[Any])(using
    Quotes
  ): Expr[Encoder[T]] =
    bound[Encoder[T]](cases.map(choice => encoderOfAny(choice.plan, self)) ++ keyPlanOf(encoding).map(encoderOfAny(_, self)), Nil) {
      encoders =>
        val key = encoders.drop(cases.size).headOption
        '{ JsonCodecs.choiceEncoder[T](${ Expr.ofList(cases.zip(encoders).map(caseEncoder[T](_, _, encoding, key))) }) }
    }

  private def keyPlanOf(encoding: ChoiceEncoding): Option[JsonPlan] =
    encoding match {
      case ChoiceEncoding.Field(_, key) => key
      case ChoiceEncoding.Wrapped       => None
    }

  private def caseEncoder[T: Type](choice: JsonCase, encoder: Expr[Any], encoding: ChoiceEncoding, key: Option[Expr[Any]])(using
    quotes: Quotes
  ): Expr[T => Option[Json]] =
    choice.plan match {
      case JsonPlan.Singleton(single) =>
        '{ (value: T) => Option.when(value == ${ singletonOf[T](single) })(${ labelled(choice, '{ Json.obj() }, encoding, key) }) }
      case _                          => typeTested[T](choice, encoder, encoding, key)
    }

  private def labelled(choice: JsonCase, json: Expr[Json], encoding: ChoiceEncoding, key: Option[Expr[Any]])(using
    Quotes
  ): Expr[Json] =
    encoding match {
      case ChoiceEncoding.Wrapped            => '{ JsonCodecs.wrapped(${ Expr(choice.name) }, $json) }
      case ChoiceEncoding.Field(field, plan) =>
        '{ JsonCodecs.discriminated(${ Expr(field) }, ${ keyJson(choice, plan, key) }, $json) }
    }

  private def keyJson(choice: JsonCase, plan: Option[JsonPlan], key: Option[Expr[Any]])(using Quotes): Expr[Json] =
    (choice.key, plan, key) match {
      case (Some(single), Some(keyPlan), Some(encoder)) => keyPlan.tpe match {
          case '[k] => '{ ${ encoder.asExprOf[Encoder[k]] }.apply(${ singletonOf[k](single) }) }
        }
      case _                                            => '{ Json.fromString(${ Expr(choice.name) }) }
    }

  private def typeTested[T: Type](choice: JsonCase, encoder: Expr[Any], encoding: ChoiceEncoding, key: Option[Expr[Any]])(using
    quotes: Quotes
  ): Expr[T => Option[Json]] = {
    import quotes.reflect.*
    choice.plan.tpe match {
      case '[c] =>
        val test = Expr
          .summon[TypeTest[T, c]]
          .getOrElse(report.errorAndAbort(s"No type test for the case ${choice.name} of ${TypeRepr.of[T].show}"))
        '{ (value: T) =>
          $test.unapply(value).map(matched =>
            ${ labelled(choice, '{ ${ encoder.asExprOf[Encoder[c]] }.apply(matched) }, encoding, key) }
          )
        }
    }
  }

  private def choiceDecoder[T: Type](cases: List[JsonCase], encoding: ChoiceEncoding, self: Expr[Any])(using
    quotes: Quotes
  ): Expr[Decoder[T]] = {
    import quotes.reflect.*
    val name = Expr(TypeRepr.of[T].typeSymbol.name)
    bound[Decoder[T]](cases.map(choice => decoderOfAny(choice.plan, self)) ++ keyPlanOf(encoding).map(decoderOfAny(_, self)), Nil) {
      decoders =>
        val pairs = cases.zip(decoders)
        (encoding, decoders.drop(cases.size).headOption) match {
          case (ChoiceEncoding.Wrapped, _)                          => '{ JsonCodecs.choiceDecoder[T]($name, ${ namedDecoders[T](pairs) }) }
          case (ChoiceEncoding.Field(field, _), None)               =>
            '{
              JsonCodecs.discriminatedDecoder[T, String](
                $name,
                ${ Expr(field) },
                Decoder.decodeString,
                ${ namedDecoders[T](pairs) },
                identity
              )
            }
          case (ChoiceEncoding.Field(field, Some(plan)), Some(key)) => keyedDecoder[T](name, field, plan, key, pairs)
          case (ChoiceEncoding.Field(_, None), Some(_))             => report.errorAndAbort("A discriminator without an enum has no decoder")
        }
    }
  }

  private def namedDecoders[T: Type](pairs: List[(JsonCase, Expr[Any])])(using Quotes): Expr[List[(String, Decoder[T])]] =
    Expr.ofList(pairs.flatMap((choice, decoder) =>
      choice.names.map(name => caseDecoder[T, String](Expr(name), choice.plan, decoder))
    ))

  private def keyedDecoder[T: Type](
    name:  Expr[String],
    field: String,
    plan:  JsonPlan,
    key:   Expr[Any],
    pairs: List[(JsonCase, Expr[Any])]
  )(using quotes: Quotes): Expr[Decoder[T]] = {
    import quotes.reflect.*
    plan.tpe match {
      case '[k] =>
        val keyed = pairs.map((choice, decoder) =>
          choice.key.fold(report.errorAndAbort(s"The case ${choice.name} has no value of its discriminator"))(single =>
            caseDecoder[T, k](singletonOf[k](single), choice.plan, decoder)
          )
        )
        '{
          JsonCodecs.discriminatedDecoder[T, k](
            $name,
            ${ Expr(field) },
            ${ key.asExprOf[Decoder[k]] },
            ${ Expr.ofList(keyed) },
            _.toString
          )
        }
    }
  }

  private def caseDecoder[T: Type, K: Type](key: Expr[K], plan: JsonPlan, decoder: Expr[Any])(using Quotes): Expr[(K, Decoder[T])] =
    plan.tpe match {
      case '[c] => '{ ($key, ${ decoder.asExprOf[Decoder[c]] }.map((matched: c) => ${ 'matched.asExprOf[T] })) }
    }

  private def encoderOfAny(plan: JsonPlan, self: Expr[Any])(using Quotes): Expr[Any] =
    plan.tpe match {
      case '[t] => encoderOf[t](plan, self)
    }

  private def decoderOfAny(plan: JsonPlan, self: Expr[Any])(using Quotes): Expr[Any] =
    plan.tpe match {
      case '[t] => decoderOf[t](plan, self)
    }

  private def bound[R: Type](pending: List[Expr[Any]], names: List[Expr[Any]])(body: List[Expr[Any]] => Expr[R])(using
    Quotes
  ): Expr[R] =
    pending match {
      case Nil          => body(names.reverse)
      case next :: rest => bindOne[R](next, rest, names, body)
    }

  private def bindOne[R: Type](next: Expr[Any], rest: List[Expr[Any]], names: List[Expr[Any]], body: List[Expr[Any]] => Expr[R])(
    using Quotes
  ): Expr[R] =
    next match {
      case '{ $codec: c } =>
        '{
          val instance: c = $codec
          ${ bound[R](rest, 'instance :: names)(body) }
        }
    }

  private def definitionOf[T: Type](annotated: Boolean, cases: List[String])(using
    quotes: Quotes
  ): Expr[dev.coilix.config.enums.EnumDefinition] = {
    import quotes.reflect.*
    val tag       = summoned[ClassTag[T]]
    val companion = Ref(TypeRepr.of[T].typeSymbol.companionModule)
    if (annotated) '{ JsonCodecs.annotatedEnum[T](using $tag) }
    else {
      val named = cases.map(name => '{ (${ Expr(name) }, ${ Select.unique(companion, name).asExprOf[T] }) })
      '{ JsonCodecs.plainEnum[T](${ Expr.ofList(named) })(using $tag) }
    }
  }

  private def singletonOf[T: Type](single: Type[?])(using quotes: Quotes): Expr[T] = {
    import quotes.reflect.*
    single match {
      case '[s] =>
        TypeRepr.of[s] match {
          case reference: TermRef => Ref.term(reference).asExprOf[T]
          case other => report.errorAndAbort(s"${other.show} is not a case object")
        }
    }
  }

  private def created[T: Type](arguments: List[Expr[Any]])(using quotes: Quotes): Expr[T] = {
    import quotes.reflect.*
    val tpe     = TypeRepr.of[T]
    val created = New(Inferred(tpe)).select(tpe.typeSymbol.primaryConstructor)
    val typed   = tpe match {
      case AppliedType(_, types) => created.appliedToTypes(types)
      case _                     => created
    }
    typed.appliedToArgs(arguments.map(_.asTerm)).asExprOf[T]
  }

  private def summoned[A: Type](using quotes: Quotes): Expr[A] = {
    import quotes.reflect.*
    Expr.summon[A].getOrElse(report.errorAndAbort(s"No given ${TypeRepr.of[A].show}"))
  }
}
