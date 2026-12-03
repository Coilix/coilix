package dev.coilix.json

import dev.coilix.common.shape.Shape
import io.circe.ACursor
import io.circe.Decoder
import io.circe.Encoder
import io.circe.HCursor
import io.circe.Json

/**
 * The handle of a type that is written and read as JSON.
 *
 * `derives JsonObject` gives the type a circe `Encoder` and `Decoder` at once, with the rules of
 * [[dev.coilix.json.EncoderObject]] and [[dev.coilix.json.DecoderObject]]:
 *
 * ```scala
 * import dev.coilix.json.JsonObject
 *
 * @ValueType
 * case class Vin(value: String)
 *
 * @Enumerated
 * enum Fuel {
 *   case Petrol, Diesel
 *   @EnumName("electric") case Electric
 * }
 *
 * case class Vehicle(vin: Vin, fuel: Fuel, owner: Option[String]) derives JsonObject
 * ```
 *
 * `Vehicle(Vin("WVWZZZ1KZ6W000001"), Fuel.Electric, None)` is written as
 * `{"vin":"WVWZZZ1KZ6W000001","fuel":"electric","owner":null}`. A case class is an object of its fields, a
 * [[dev.coilix.annotation.ValueType]] its inner value, an enum without parameters the name of its case (with the names of
 * [[dev.coilix.annotation.Enumerated]] and [[dev.coilix.annotation.EnumName]]), and a sealed trait or an enum with
 * parameters an object with one field named after the case, such as `{"Electric":{"range":420}}`.
 *
 * @tparam A
 *   the type that is written and read
 */
trait JsonObject[A] extends EncoderObject[A] with DecoderObject[A]

/** Derives and creates [[dev.coilix.json.JsonObject]] handles. */
object JsonObject {

  /** Derives the handle of `A` from its fields or cases at compile time; it is what `derives JsonObject` calls. */
  inline def derived[A]: JsonObject[A] = ${ JsonMacro.jsonObject[A] }

  /**
   * Derives the handle of `A` with the changes of `shape`, checked at compile time; a companion gives it as a `given`:
   *
   * ```scala
   * object Vehicle {
   *   given JsonObject[Vehicle] = JsonObject.shaped(Shape[Vehicle].removeField(_.internalId).renameField(_.registeredAt, "since"))
   * }
   * ```
   *
   * The shape is written in the call, as calls on `Shape[A]`, because the macro reads it as it is written.
   */
  inline def shaped[A](inline shape: Shape[A]): JsonObject[A] = ${ JsonMacro.shapedJsonObject[A]('shape) }

  /** A handle that writes with `encoder` and reads with `decoder`, created on its first use. */
  def instance[A](encoder: => Encoder[A], decoder: => Decoder[A]): JsonObject[A] =
    new JsonObject[A] {
      private lazy val writer = encoder

      private lazy val reader = decoder

      override def apply(value: A): Json = writer(value)

      override def apply(cursor: HCursor): Decoder.Result[A] = reader(cursor)

      override def tryDecode(cursor: ACursor): Decoder.Result[A] = reader.tryDecode(cursor)
    }
}
