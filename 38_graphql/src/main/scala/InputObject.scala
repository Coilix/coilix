package dev.coilix.graphql

import dev.coilix.json.DecoderObject
import io.circe.ACursor
import io.circe.Decoder
import io.circe.HCursor
import sangria.macros.derive.GraphQLInputTypeLookup
import sangria.marshalling.FromInput
import sangria.marshalling.InputParsingError
import sangria.marshalling.circe.CirceResultMarshaller
import sangria.schema.InputType

/**
 * The handle of a type that is read from GraphQL input, such as the argument of a mutation.
 *
 * `derives InputObject` gives the type its Sangria input type and a circe `Decoder` at once. The input type is found by the
 * derivation of Sangria (`deriveInputObjectType`, `deriveObjectType` with arguments) and by Sangria arguments, also for its
 * `Option`, `List` and `Seq`, without imports:
 *
 * ```scala
 * import dev.coilix.graphql.InputObject
 *
 * case class BookVisit(vin: Vin, fuel: Fuel, note: EditOption[String]) derives InputObject
 *
 * val visit = Argument("visit", summon[InputObject[BookVisit]].graphqlType)
 * ```
 *
 * A case class is the input object `<Name>Input` of its fields, a [[dev.coilix.annotation.ValueType]] the scalar of its
 * inner value, an enum without parameters an enum of its JSON names, an [[dev.coilix.common.edit.EditOption]] the input
 * object `<Inner>Edit` with one field `value`, and a sealed trait or an enum with parameters an input object with one field
 * for each case, marked `@oneOf`. GraphQL input is read by the decoder, so it has the same names, checks and messages as the
 * JSON of the type.
 *
 * @tparam A
 *   the type that is read
 */
trait InputObject[A] extends DecoderObject[A] with GraphQLInputTypeLookup[A, A] with FromInput[A] {

  /** The input type of Sangria, tagged as Sangria tags it. */
  def inputType: InputType[?]

  /** The input type of Sangria for `A`, as Sangria arguments and derivation take it. */
  final override def graphqlType: InputType[A] = GraphQLTypes.untagged(inputType)

  /** Builds the input as JSON, which the decoder then reads. */
  final override val marshaller: CirceResultMarshaller.type = CirceResultMarshaller

  /** Reads the input built by [[marshaller]], or fails the query with the message of the decoder. */
  final override def fromResult(node: marshaller.Node): A =
    decodeJson(node).fold(failure => throw InputParsingError(Vector(failure.getMessage)), identity)
}

/** Derives and creates [[dev.coilix.graphql.InputObject]] handles. */
object InputObject {

  /** Derives the handle of `A` from its fields or cases at compile time; it is what `derives InputObject` calls. */
  inline def derived[A]: InputObject[A] = ${ GraphQLMacro.inputObject[A] }

  /** A handle that reads with `decoder` and has the input type `inputType`, both created on their first use. */
  def instance[A](decoder: => Decoder[A], inputType: => InputType[?]): InputObject[A] = {
    lazy val reader  = decoder
    lazy val graphQL = inputType
    new InputObject[A] {
      override def inputType: InputType[?] = graphQL

      override def apply(cursor: HCursor): Decoder.Result[A] = reader(cursor)

      override def tryDecode(cursor: ACursor): Decoder.Result[A] = reader.tryDecode(cursor)
    }
  }
}
