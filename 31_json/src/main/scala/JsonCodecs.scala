package dev.coilix.json

import dev.coilix.common.ClassTags.runtimeTypeOf
import dev.coilix.common.edit.EditOption
import dev.coilix.config.enums.EnumCase
import dev.coilix.config.enums.EnumDefinition
import dev.coilix.config.enums.EnumResolver
import io.circe.ACursor
import io.circe.CursorOp
import io.circe.Decoder
import io.circe.DecodingFailure
import io.circe.Encoder
import io.circe.HCursor
import io.circe.Json
import java.util.Locale
import scala.reflect.ClassTag
import scala.util.Try

/**
 * The encoders and decoders that derived handles are built from; the code that `derives JsonObject` generates calls them,
 * and they can also be used on their own.
 */
object JsonCodecs {

  /** The name of the field that holds the new value of an [[dev.coilix.common.edit.EditOption]]. */
  val EditValue: String = "value"

  /** Writes a [[dev.coilix.annotation.ValueType]] as its inner value, taken by `unwrap`. */
  def valueEncoder[V, I](inner: Encoder[I], unwrap: V => I): Encoder[V] =
    inner.contramap(unwrap)

  /**
   * Reads a [[dev.coilix.annotation.ValueType]] from its inner value through `create`, so that a check in its constructor
   * turns into a decoding failure with only its message, without the stack trace of the failure.
   */
  def valueDecoder[V, I](inner: Decoder[I], create: I => V): Decoder[V] =
    inner.emap(value => Try(create(value)).toEither.left.map(rejection))

  /** The cases of an enum with [[dev.coilix.annotation.Enumerated]], named as the configuration names them. */
  def annotatedEnum[E: ClassTag]: EnumDefinition =
    EnumResolver.default.resolve(runtimeTypeOf[E])

  /** The cases of an enum without [[dev.coilix.annotation.Enumerated]], named as in the code. */
  def plainEnum[E: ClassTag](cases: List[(String, E)]): EnumDefinition =
    EnumDefinition(runtimeTypeOf[E], cases.map((name, value) => EnumCase(boxed(value), name)))

  /** Writes a case of an enum as its name. */
  def enumEncoder[E](definition: EnumDefinition): Encoder[E] =
    Encoder.encodeString.contramap(value => definition.nameOf(boxed(value)))

  /**
   * Reads a case of an enum by its name or an alias, and fails with the accepted names for any other text. A name read into
   * the [[dev.coilix.annotation.EnumOther]] case is reported to [[dev.coilix.common.unrecognized.UnrecognizedValues]] with
   * its JSON path.
   */
  def enumDecoder[E: ClassTag](definition: EnumDefinition): Decoder[E] =
    Decoder.instance(cursor =>
      Decoder.decodeString(cursor).flatMap(name =>
        caseOf[E](definition, name).left.map(DecodingFailure(_, cursor.history)).map(reported(definition, _, cursor))
      )
    )

  /**
   * Writes an edit: `NoEdit` as `null`, `SetTo(None)` as `{"value":null}` and `SetTo(Some(value))` as `{"value":...}`.
   */
  def editEncoder[T](inner: Encoder[T]): Encoder[EditOption[T]] =
    Encoder.instance(_.fold(Json.Null, Json.obj(EditValue -> Json.Null))(value => Json.obj(EditValue -> inner(value))))

  /**
   * Reads an edit written by [[editEncoder]]; a missing field also reads as `NoEdit`, and an object without the `value`
   * field fails.
   */
  def editDecoder[T](inner: Decoder[T]): Decoder[EditOption[T]] =
    new Decoder[EditOption[T]] {
      override def apply(cursor: HCursor): Decoder.Result[EditOption[T]] =
        if (cursor.value.isNull) Right(EditOption.NoEdit) else editOf(inner, cursor)

      override def tryDecode(cursor: ACursor): Decoder.Result[EditOption[T]] =
        cursor match {
          case present: HCursor => apply(present)
          case _ => Right(EditOption.NoEdit)
        }
    }

  /** Writes a case class as an object of the fields that `fields` lists. */
  def recordEncoder[T](fields: T => List[(String, Json)]): Encoder[T] =
    Encoder.instance(value => Json.fromFields(fields(value)))

  /** Reads a case class with `read`, after checking that the JSON is an object. */
  def recordDecoder[T](read: HCursor => Decoder.Result[T]): Decoder[T] =
    Decoder.instance(cursor => if (cursor.value.isObject) read(cursor) else Left(notObject(cursor)))

  /** Writes a case of a sealed type with the first of `cases` that matches it. */
  def choiceEncoder[T](cases: List[T => Option[Json]]): Encoder[T] =
    Encoder.instance(value => cases.iterator.map(_(value)).collectFirst { case Some(json) => json }.getOrElse(Json.Null))

  /** Reads a case of the sealed type `name` from an object with one field named after the case. */
  def choiceDecoder[T](name: String, cases: List[(String, Decoder[T])]): Decoder[T] =
    Decoder.instance(cursor => chosen(name, cases, cursor))

  /** An object with the single field `name`, which is how a case of a sealed type is written. */
  def wrapped(name: String, json: Json): Json =
    Json.obj(name -> json)

  /** The object `json` with the field `field` naming its case by `key` first, which is how a discriminated case is written. */
  def discriminated(field: String, key: Json, json: Json): Json =
    json.mapObject(fields => (field -> key) +: fields)

  /**
   * Reads a case of the sealed type `name` from an object whose field `field` names the case: `key` reads the field, and the
   * case with an equal key reads the object; `show` writes the keys in the message about an unknown case.
   */
  def discriminatedDecoder[T, K](
    name:  String,
    field: String,
    key:   Decoder[K],
    cases: List[(K, Decoder[T])],
    show:  K => String
  ): Decoder[T] =
    Decoder.instance(cursor =>
      key
        .tryDecode(cursor.downField(field))
        .flatMap(found => cases.find(_._1 == found).toRight(unknownDiscriminator(name, field, cases.map(c => show(c._1)), cursor)))
        .flatMap(_._2(cursor))
    )

  /** Writes with `base` after the changes of `before`, adding the fields of `added` computed from the changed value. */
  def shapedEncoder[T](base: Encoder[T], before: List[T => T], added: List[(String, T => Json)]): Encoder[T] =
    Encoder.instance { value =>
      val changed = before.foldLeft(value)((current, change) => change(current))
      base(changed).mapObject(fields => added.foldLeft(fields)((current, field) => current.add(field._1, field._2(changed))))
    }

  /** Reads with `base` and applies the changes of `after`. */
  def shapedDecoder[T](base: Decoder[T], after: List[T => T]): Decoder[T] =
    base.map(value => after.foldLeft(value)((current, change) => change(current)))

  /** Writes a case object as an empty object. */
  def emptyEncoder[T]: Encoder[T] =
    Encoder.instance(_ => Json.obj())

  private def rejection(failure: Throwable): String =
    Option(failure.getMessage).fold(failure.getClass.getSimpleName)(_.stripPrefix(RequirementFailed))

  private val RequirementFailed: String = "requirement failed: "

  private def reported[E](definition: EnumDefinition, value: E, cursor: HCursor): E = {
    val _ = definition.reported(boxed(value), s"the JSON path ${pathOf(cursor)}")
    value
  }

  private def pathOf(cursor: HCursor): String =
    Option(CursorOp.opsToPath(cursor.history)).filter(_.nonEmpty).getOrElse(".")

  private def caseOf[E: ClassTag](definition: EnumDefinition, name: String): Either[String, E] =
    definition
      .find(name)
      .collect { case value: E => value }
      .toRight(s"Unknown ${definition.enumType.getSimpleName} '$name', expected one of: ${definition.names.mkString(", ")}")

  private def editOf[T](inner: Decoder[T], cursor: HCursor): Decoder.Result[EditOption[T]] = {
    val value = cursor.downField(EditValue)
    if (value.succeeded) Decoder.decodeOption(using inner).tryDecode(value).map(EditOption.SetTo(_))
    else Left(DecodingFailure(s"An edit must be null or an object with the field $EditValue", cursor.history))
  }

  private def chosen[T](name: String, cases: List[(String, Decoder[T])], cursor: HCursor): Decoder.Result[T] =
    cursor.keys.map(_.toList) match {
      case Some(List(key)) =>
        cases.find(_._1 == key).fold(Left(unknownCase(name, cases, cursor)))(_._2.tryDecode(cursor.downField(key)))
      case _               => Left(unknownCase(name, cases, cursor))
    }

  private def unknownCase[T](name: String, cases: List[(String, Decoder[T])], cursor: HCursor): DecodingFailure =
    DecodingFailure(
      s"$name must be an object with one field named after its case: ${cases.map(_._1).mkString(", ")}",
      cursor.history
    )

  private def unknownDiscriminator[T](
    name:   String,
    field:  String,
    names:  List[String],
    cursor: HCursor
  ): DecodingFailure =
    DecodingFailure(s"$name must have the field $field naming its case: ${names.mkString(", ")}", cursor.history)

  private def notObject(cursor: HCursor): DecodingFailure =
    DecodingFailure(s"Expected an object, but got ${cursor.value.name.toLowerCase(Locale.ROOT)}", cursor.history)

  /** Every value of a reference type is an `AnyRef`, and the JVM boxes the others, so the cast always succeeds. */
  @SuppressWarnings(Array("org.wartremover.warts.AsInstanceOf"))
  private def boxed(value: Any): AnyRef = value.asInstanceOf[AnyRef]
}
