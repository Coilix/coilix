package dev.coilix.graphql

import dev.coilix.common.edit.EditOption
import dev.coilix.config.enums.EnumDefinition
import io.circe.Encoder
import io.circe.Json
import sangria.ast
import sangria.macros.derive.GraphQLInputTypeLookup
import sangria.marshalling.InputUnmarshaller
import sangria.marshalling.ToInput
import sangria.marshalling.circe.CirceInputUnmarshaller
import sangria.schema.EnumType
import sangria.schema.EnumValue
import sangria.schema.InputField
import sangria.schema.InputObjectType
import sangria.schema.InputType
import sangria.schema.ListInputType
import sangria.schema.Named
import sangria.schema.ObjectType
import sangria.schema.OptionInputType
import sangria.schema.OutputType
import sangria.schema.ScalarAlias
import sangria.schema.ScalarType
import sangria.schema.UnionType
import scala.util.Try

/**
 * The Sangria types that derived handles are built from; the code that `derives InputObject` and `derives OutputObject`
 * generates calls them, and they can also be used on their own.
 */
object GraphQLTypes {

  /** The name of the field that holds the new value of an [[dev.coilix.common.edit.EditOption]]. */
  val EditValue: String = "value"

  /** The name of the directive that marks an input object whose fields are cases, of which exactly one is given. */
  val OneOf: String = "oneOf"

  /**
   * A [[dev.coilix.annotation.ValueType]] as the scalar of its inner value: written by `unwrap` and read through `create`,
   * so that a check in its constructor rejects the value with its message.
   */
  def valueType[V, I](inner: ScalarType[I], unwrap: V => I, create: I => V): ScalarAlias[V, I] =
    ScalarAlias[V, I](inner, unwrap, value => Try(create(value)).toEither.left.map(failure => RejectedValue(rejection(failure))))

  /** An enum without parameters as the GraphQL enum `name` of `cases`, named as `definition` names them in JSON. */
  def enumType[E](name: String, definition: EnumDefinition, cases: List[E]): EnumType[E] =
    EnumType[E](name, values = cases.map(value => EnumValue[E](definition.nameOf(boxed(value)), value = value)))

  /**
   * An [[dev.coilix.common.edit.EditOption]] of `inner` as the input object `<Inner>Edit` with the nullable field `value`:
   * `null` or a missing field leaves the value unchanged, `{value: null}` clears it and `{value: x}` sets it.
   */
  def editType[T](inner: InputType[?]): InputObjectType[EditOption[T]] =
    InputObjectType[EditOption[T]](
      s"${nameOf(inner)}Edit",
      Some(s"A change of a value of type ${nameOf(inner)}: null keeps it, $EditValue: null clears it"),
      () => List(field(EditValue, OptionInputType(inner))),
      Vector.empty,
      Vector.empty
    )

  /**
   * The lookup of an [[dev.coilix.common.edit.EditOption]] field for the derivation of Sangria: the [[editType]] of `inner`,
   * optional, because a missing edit leaves the value unchanged.
   */
  def editLookup[T](inner: InputType[?]): GraphQLInputTypeLookup[EditOption[T], Option[EditOption[T]]] =
    new GraphQLInputTypeLookup[EditOption[T], Option[EditOption[T]]] {
      override def graphqlType: InputType[Option[EditOption[T]]] = OptionInputType(untagged[EditOption[T]](editType[T](inner)))
    }

  /** A sealed type as the input object `<name>Input` with a field for each of `cases`, of which exactly one is given. */
  def oneOfType[A](name: String, cases: () => List[(String, InputType[?])]): InputObjectType[A] =
    InputObjectType[A](
      inputName(name),
      None,
      () => cases().map((caseName, caseType) => field(caseName, OptionInputType(caseType))),
      Vector(ast.Directive(OneOf)),
      Vector.empty
    )

  /** A sealed type as the union `name` of the object types of its cases. */
  def unionType[A](name: String, cases: () => List[ObjectType[Any, ?]]): OutputType[A] =
    typed[A](UnionType[Any](name, typesFn = cases))

  /** Writes a default value of an input field as JSON with `encoder`, which is how Sangria shows it in the schema. */
  def toInput[T](encoder: Encoder[T]): ToInput[T, Json] =
    new ToInput[T, Json] {
      override def toInput(value: T): (Json, InputUnmarshaller[Json]) = (encoder(value), CirceInputUnmarshaller)
    }

  /** An optional input of `inner`. */
  def optionalInput(inner: InputType[?]): InputType[?] =
    OptionInputType(inner)

  /** A list input of `inner`. */
  def listInput(inner: InputType[?]): InputType[?] =
    ListInputType(inner)

  /** The name of the input object of the type `name`. */
  def inputName(name: String): String =
    s"${name}Input"

  /**
   * `inputType` as the input type of `A`: Sangria tags input types with how it reads them, and the tag exists only at compile
   * time, so the value is the same.
   */
  @SuppressWarnings(Array("org.wartremover.warts.AsInstanceOf"))
  def untagged[A](inputType: InputType[?]): InputType[A] =
    inputType.asInstanceOf[InputType[A]]

  private def field(name: String, fieldType: InputType[?]): InputField[?] =
    InputField(name, fieldType, None, None, None, Vector.empty, Vector.empty)

  private def nameOf(inputType: InputType[?]): String =
    inputType match {
      case named: Named => named.name
      case OptionInputType(inner) => nameOf(inner)
      case ListInputType(inner)   => s"${nameOf(inner)}List"
    }

  private def rejection(failure: Throwable): String =
    Option(failure.getMessage).fold(failure.getClass.getSimpleName)(_.stripPrefix(RequirementFailed))

  private val RequirementFailed: String = "requirement failed: "

  /** A union holds values of the cases of `A`, and Sangria picks the case by its class, so the value is the same. */
  @SuppressWarnings(Array("org.wartremover.warts.AsInstanceOf"))
  private def typed[A](union: UnionType[Any]): OutputType[A] =
    union.asInstanceOf[OutputType[A]]

  /** Every value of a reference type is an `AnyRef`, and the JVM boxes the others, so the cast always succeeds. */
  @SuppressWarnings(Array("org.wartremover.warts.AsInstanceOf"))
  private def boxed(value: Any): AnyRef = value.asInstanceOf[AnyRef]
}
