package dev.coilix.json

import dev.coilix.common.shape.Shape
import io.circe.Encoder
import io.circe.Json

/**
 * The handle of a type that is only written as JSON, such as a response.
 *
 * `derives EncoderObject` gives the type a circe `Encoder`, also for its `Option`, `List`, `Vector`, `Set`, `Seq` and
 * `Map[String, _]`. A type with only this handle cannot be read: there is no `Decoder` for it.
 *
 * ```scala
 * import dev.coilix.json.EncoderObject
 *
 * case class Receipt(order: OrderId, total: BigDecimal, status: OrderStatus) derives EncoderObject
 * ```
 *
 * Fields of a [[dev.coilix.annotation.ValueType]] are written as their inner value, enums without parameters as the name of
 * their case, [[dev.coilix.common.edit.EditOption]] in the format of edits, and other fields by their own encoder. A field
 * of type [[dev.coilix.config.valuetype.Secret]] does not compile, because a secret is never written.
 *
 * @tparam A
 *   the type that is written
 */
trait EncoderObject[A] extends Encoder[A]

/** Derives and creates [[dev.coilix.json.EncoderObject]] handles. */
object EncoderObject {

  /** Derives the handle of `A` from its fields or cases at compile time; it is what `derives EncoderObject` calls. */
  inline def derived[A]: EncoderObject[A] = ${ JsonMacro.encoderObject[A] }

  /**
   * Derives the handle of `A` with the changes of `shape`, checked at compile time; a companion gives it as a `given`:
   *
   * ```scala
   * object Vehicle {
   *   given EncoderObject[Vehicle] = EncoderObject.shaped(Shape[Vehicle].removeField(_.internalId).renameField(_.registeredAt, "since"))
   * }
   * ```
   *
   * The shape is written in the call, as calls on `Shape[A]`, because the macro reads it as it is written.
   */
  inline def shaped[A](inline shape: Shape[A]): EncoderObject[A] = ${ JsonMacro.shapedEncoderObject[A]('shape) }

  /** A handle that writes with `encoder`, created on its first use so that a type can refer to itself. */
  def instance[A](encoder: => Encoder[A]): EncoderObject[A] =
    new EncoderObject[A] {
      private lazy val delegate = encoder

      override def apply(value: A): Json = delegate(value)
    }
}
