package dev.coilix.graphql

import dev.coilix.json.EncoderObject
import io.circe.Encoder
import io.circe.Json
import sangria.macros.derive.DeriveObjectSetting
import sangria.macros.derive.GraphQLOutputTypeLookup
import sangria.schema.OutputType

/**
 * The handle of a type that is returned in GraphQL output, such as the result of a query.
 *
 * `derives OutputObject` gives the type its Sangria output type and a circe `Encoder` at once. The output type is found by
 * the derivation of Sangria (`deriveObjectType`) and by fields declared by hand, also for its `Option` and collections,
 * without imports:
 *
 * ```scala
 * import dev.coilix.graphql.OutputObject
 *
 * case class Visit(vin: Vin, fuel: Fuel, workshop: Option[Workshop]) derives OutputObject
 *
 * val visits = Field("visits", ListType(summon[OutputObject[Visit]].graphqlType), resolve = _.ctx.visits)
 * ```
 *
 * A case class is the object type of its fields, as `deriveObjectType` of Sangria makes it, a
 * [[dev.coilix.annotation.ValueType]] the scalar of its inner value, an enum without parameters an enum of its JSON names,
 * and a sealed trait or an enum with parameters the union of its cases, which must be case classes. The types do not read the
 * context of a query: a type with such fields has a [[dev.coilix.graphql.ContextObject]] instead.
 *
 * A type that is both read and returned derives both handles, `derives InputObject, OutputObject`, instead of a JSON handle.
 *
 * @tparam A
 *   the type that is returned
 */
trait OutputObject[A] extends EncoderObject[A] with GraphQLOutputTypeLookup[A] {

  /** The output type of Sangria. */
  def outputType: OutputType[A]

  /** The output type of Sangria, as its derivation takes it. */
  final override def graphqlType: OutputType[A] = outputType
}

/** Derives and creates [[dev.coilix.graphql.OutputObject]] handles. */
object OutputObject {

  /** Derives the handle of `A` from its fields or cases at compile time; it is what `derives OutputObject` calls. */
  inline def derived[A]: OutputObject[A] = ${ GraphQLMacro.outputObject[A] }

  /**
   * Derives the handle of the case class `A` with the settings of `deriveObjectType` of Sangria; a companion gives it as a
   * `given`:
   *
   * ```scala
   * object Visit {
   *   given OutputObject[Visit] = OutputObject.configured(
   *     ObjectTypeDescription("A visit at the workshop"),
   *     ExcludeFields("internalId")
   *   )
   * }
   * ```
   *
   * The settings are written in the call, because the macro of Sangria reads them as they are written.
   */
  inline def configured[A](inline settings: DeriveObjectSetting[Any, A]*): OutputObject[A] =
    ${ GraphQLMacro.configuredOutputObject[A]('settings) }

  /** A handle that writes with `encoder` and has the output type `outputType`, both created on their first use. */
  def instance[A](encoder: => Encoder[A], outputType: => OutputType[A]): OutputObject[A] = {
    lazy val writer  = encoder
    lazy val graphQL = outputType
    new OutputObject[A] {
      override def outputType: OutputType[A] = graphQL

      override def apply(value: A): Json = writer(value)
    }
  }
}
