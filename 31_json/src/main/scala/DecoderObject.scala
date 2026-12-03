package dev.coilix.json

import dev.coilix.common.shape.Shape
import io.circe.ACursor
import io.circe.Decoder
import io.circe.HCursor

/**
 * The handle of a type that is only read from JSON, such as a request.
 *
 * `derives DecoderObject` gives the type a circe `Decoder`, also for its `Option`, `List`, `Vector`, `Set`, `Seq` and
 * `Map[String, _]`. A type with only this handle cannot be written: there is no `Encoder` for it.
 *
 * ```scala
 * import dev.coilix.json.DecoderObject
 *
 * case class SignIn(login: String, password: Secret) derives DecoderObject
 * ```
 *
 * A missing field of type `Option` reads as `None` and a missing [[dev.coilix.common.edit.EditOption]] as `NoEdit`; any
 * other missing field fails with its path. A [[dev.coilix.annotation.ValueType]] is created through its constructor, so its
 * checks reject invalid values.
 *
 * @tparam A
 *   the type that is read
 */
trait DecoderObject[A] extends Decoder[A]

/** Derives and creates [[dev.coilix.json.DecoderObject]] handles. */
object DecoderObject {

  /** Derives the handle of `A` from its fields or cases at compile time; it is what `derives DecoderObject` calls. */
  inline def derived[A]: DecoderObject[A] = ${ JsonMacro.decoderObject[A] }

  /**
   * Derives the handle of `A` with the changes of `shape`, checked at compile time; a companion gives it as a `given`:
   *
   * ```scala
   * object Vehicle {
   *   given DecoderObject[Vehicle] = DecoderObject.shaped(Shape[Vehicle].removeField(_.internalId).renameField(_.registeredAt, "since"))
   * }
   * ```
   *
   * The shape is written in the call, as calls on `Shape[A]`, because the macro reads it as it is written.
   */
  inline def shaped[A](inline shape: Shape[A]): DecoderObject[A] = ${ JsonMacro.shapedDecoderObject[A]('shape) }

  /** A handle that reads with `decoder`, created on its first use so that a type can refer to itself. */
  def instance[A](decoder: => Decoder[A]): DecoderObject[A] =
    new DecoderObject[A] {
      private lazy val delegate = decoder

      override def apply(cursor: HCursor): Decoder.Result[A] = delegate(cursor)

      override def tryDecode(cursor: ACursor): Decoder.Result[A] = delegate.tryDecode(cursor)
    }
}
