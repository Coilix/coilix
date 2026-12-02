package dev.coilix.json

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

  def encoderObject[A: Type](using Quotes): Expr[EncoderObject[A]] = {
    val plan = JsonPlanner.root[A](JsonDirection.Encoding)
    '{
      lazy val self: EncoderObject[A] = EncoderObject.instance[A](${ encoderOf[A](plan, 'self) })
      self
    }
  }

  def decoderObject[A: Type](using Quotes): Expr[DecoderObject[A]] = {
    val plan = JsonPlanner.root[A](JsonDirection.Decoding)
    '{
      lazy val self: DecoderObject[A] = DecoderObject.instance[A](${ decoderOf[A](plan, 'self) })
      self
    }
  }

  def jsonObject[A: Type](using Quotes): Expr[JsonObject[A]] = {
    val writing = JsonPlanner.root[A](JsonDirection.Encoding)
    val reading = JsonPlanner.root[A](JsonDirection.Decoding)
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
      case JsonPlan.Record(_, fields)          => recordEncoder[T](fields, self)
      case JsonPlan.Choice(_, cases)           => choiceEncoder[T](cases, self)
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
      case JsonPlan.Record(_, fields)          => recordDecoder[T](fields, self)
      case JsonPlan.Choice(_, cases)           => choiceDecoder[T](cases, self)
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

  private def recordEncoder[T: Type](fields: List[(String, JsonPlan)], self: Expr[Any])(using Quotes): Expr[Encoder[T]] =
    bound[Encoder[T]](fields.map((_, plan) => encoderOfAny(plan, self)), Nil) { encoders =>
      '{ JsonCodecs.recordEncoder[T]((record: T) => ${ Expr.ofList(fields.zip(encoders).map(fieldOf[T]('record, _, _))) }) }
    }

  private def fieldOf[T: Type](record: Expr[T], field: (String, JsonPlan), encoder: Expr[Any])(using
    quotes: Quotes
  ): Expr[(String, Json)] = {
    import quotes.reflect.*
    field._2.tpe match {
      case '[f] =>
        val value = Select.unique(record.asTerm, field._1).asExprOf[f]
        '{ (${ Expr(field._1) }, ${ encoder.asExprOf[Encoder[f]] }.apply($value)) }
    }
  }

  private def recordDecoder[T: Type](fields: List[(String, JsonPlan)], self: Expr[Any])(using Quotes): Expr[Decoder[T]] =
    bound[Decoder[T]](fields.map((_, plan) => decoderOfAny(plan, self)), Nil) { decoders =>
      '{ JsonCodecs.recordDecoder[T]((cursor: HCursor) => ${ fieldsOf[T](fields.zip(decoders), Nil, 'cursor) }) }
    }

  private def fieldsOf[T: Type](
    remaining: List[((String, JsonPlan), Expr[Any])],
    values:    List[Expr[Any]],
    cursor:    Expr[HCursor]
  )(using Quotes): Expr[Either[DecodingFailure, T]] =
    remaining match {
      case Nil                             => '{ Right[DecodingFailure, T](${ created[T](values.reverse) }) }
      case ((name, plan), decoder) :: rest => nextField[T](name, plan, decoder, rest, values, cursor)
    }

  private def nextField[T: Type](
    name:      String,
    plan:      JsonPlan,
    decoder:   Expr[Any],
    remaining: List[((String, JsonPlan), Expr[Any])],
    values:    List[Expr[Any]],
    cursor:    Expr[HCursor]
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
        '{ $read($cursor.downField(${ Expr(name) })).flatMap((value: f) => ${ fieldsOf[T](remaining, 'value :: values, cursor) }) }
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

  private def choiceEncoder[T: Type](cases: List[(String, JsonPlan)], self: Expr[Any])(using Quotes): Expr[Encoder[T]] =
    bound[Encoder[T]](cases.map((_, plan) => encoderOfAny(plan, self)), Nil) { encoders =>
      '{ JsonCodecs.choiceEncoder[T](${ Expr.ofList(cases.zip(encoders).map(caseEncoder[T](_, _))) }) }
    }

  private def caseEncoder[T: Type](choice: (String, JsonPlan), encoder: Expr[Any])(using
    quotes: Quotes
  ): Expr[T => Option[Json]] = {
    import quotes.reflect.*
    val (name, plan) = choice
    plan match {
      case JsonPlan.Singleton(single) =>
        '{ (value: T) => Option.when(value == ${ singletonOf[T](single) })(JsonCodecs.wrapped(${ Expr(name) }, Json.obj())) }
      case _                          => typeTested[T](name, plan, encoder)
    }
  }

  private def typeTested[T: Type](name: String, plan: JsonPlan, encoder: Expr[Any])(using
    quotes: Quotes
  ): Expr[T => Option[Json]] = {
    import quotes.reflect.*
    plan.tpe match {
      case '[c] =>
        val test =
          Expr.summon[TypeTest[T, c]].getOrElse(report.errorAndAbort(s"No type test for the case $name of ${TypeRepr.of[T].show}"))
        '{ (value: T) =>
          $test.unapply(value).map(matched => JsonCodecs.wrapped(${ Expr(name) }, ${ encoder.asExprOf[Encoder[c]] }.apply(matched)))
        }
    }
  }

  private def choiceDecoder[T: Type](cases: List[(String, JsonPlan)], self: Expr[Any])(using quotes: Quotes): Expr[Decoder[T]] = {
    import quotes.reflect.*
    bound[Decoder[T]](cases.map((_, plan) => decoderOfAny(plan, self)), Nil) { decoders =>
      '{
        JsonCodecs.choiceDecoder[T](
          ${ Expr(TypeRepr.of[T].typeSymbol.name) },
          ${ Expr.ofList(cases.zip(decoders).map(caseDecoder[T](_, _))) }
        )
      }
    }
  }

  private def caseDecoder[T: Type](choice: (String, JsonPlan), decoder: Expr[Any])(using Quotes): Expr[(String, Decoder[T])] =
    choice._2.tpe match {
      case '[c] => '{ (${ Expr(choice._1) }, ${ decoder.asExprOf[Decoder[c]] }.map((matched: c) => ${ 'matched.asExprOf[T] })) }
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
