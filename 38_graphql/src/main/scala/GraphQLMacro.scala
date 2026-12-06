package dev.coilix.graphql

import dev.coilix.json.DecoderObject
import dev.coilix.json.EncoderObject
import sangria.macros.derive.DeriveObjectSetting
import sangria.macros.derive.InputObjectTypeName
import sangria.macros.derive.deriveInputObjectType
import sangria.macros.derive.deriveObjectType
import sangria.schema.InputType
import sangria.schema.ObjectType
import sangria.schema.OutputType
import scala.quoted.Expr
import scala.quoted.Quotes
import scala.quoted.Type

/**
 * Derives the GraphQL handles: a value type and an enum without parameters get their Sangria type directly, a case class
 * and the cases of a sealed type get it from the derivation of Sangria, called inside local `given` declarations of the
 * [[dev.coilix.graphql.GraphQLLeaf]] types it cannot find on its own. The JSON codecs come from the JSON handles.
 */
private[graphql] object GraphQLMacro {

  def inputObject[A: Type](using quotes: Quotes): Expr[InputObject[A]] = {
    import quotes.reflect.*
    val inputType = rootInput[A](TypeRepr.of[A])
    '{ InputObject.instance[A](DecoderObject.derived[A], $inputType) }
  }

  def outputObject[A: Type](using quotes: Quotes): Expr[OutputObject[A]] = {
    import quotes.reflect.*
    val outputType = rootOutput[A](TypeRepr.of[A])
    '{ OutputObject.instance[A](EncoderObject.derived[A], $outputType) }
  }

  def configuredOutputObject[A: Type](settings: Expr[Seq[DeriveObjectSetting[Any, A]]])(using
    quotes: Quotes
  ): Expr[OutputObject[A]] = {
    import quotes.reflect.*
    val tpe        = TypeRepr.of[A]
    if (!GraphQLPlanner.isRecord(tpe)) {
      report.errorAndAbort(s"${tpe.show} is not a case class: the settings of deriveObjectType apply to case classes")
    }
    val outputType = recordOutput[A](tpe, '{ deriveObjectType[Any, A]($settings*) })
    '{ OutputObject.instance[A](EncoderObject.derived[A], $outputType) }
  }

  def contextObjectType[A: Type, Ctx: Type](settings: Expr[Seq[DeriveObjectSetting[Ctx, A]]])(using
    quotes: Quotes
  ): Expr[ObjectType[Ctx, A]] = {
    import quotes.reflect.*
    val tpe    = TypeRepr.of[A]
    if (!GraphQLPlanner.isRecord(tpe)) {
      report.errorAndAbort(s"${tpe.show} is not a case class: ContextObject.derived derives the object type of a case class")
    }
    val fields = GraphQLPlanner.fieldsOf(tpe)
    GraphQLPlanner.checkContexts(fields, tpe, TypeRepr.of[Ctx])
    bound(GraphQLPlanner.leavesOf(fields, tpe, GraphQLDirection.Output), '{ deriveObjectType[Ctx, A]($settings*) })
  }

  private def rootInput[A: Type](using quotes: Quotes)(tpe: quotes.reflect.TypeRepr): Expr[InputType[?]] = {
    import quotes.reflect.*
    val name = GraphQLPlanner.nameOf(tpe.typeSymbol)
    GraphQLPlanner
      .leafOf(tpe, name)
      .map(_.value.asExprOf[InputType[?]])
      .orElse(Option.when(GraphQLPlanner.isRecord(tpe))(recordInput[A](tpe)))
      .orElse(GraphQLPlanner.casesOf(tpe).map(cases => choiceInput[A](tpe, cases)))
      .getOrElse(unsupported(tpe))
  }

  private def rootOutput[A: Type](using quotes: Quotes)(tpe: quotes.reflect.TypeRepr): Expr[OutputType[A]] = {
    import quotes.reflect.*
    val name = GraphQLPlanner.nameOf(tpe.typeSymbol)
    GraphQLPlanner
      .leafOf(tpe, name)
      .map(_.value.asExprOf[OutputType[A]])
      .orElse(Option.when(GraphQLPlanner.isRecord(tpe))(recordOutput[A](tpe, '{ deriveObjectType[Any, A]() })))
      .orElse(GraphQLPlanner.casesOf(tpe).map(cases => choiceOutput[A](tpe, cases)))
      .getOrElse(unsupported(tpe))
  }

  private def recordInput[A: Type](using quotes: Quotes)(tpe: quotes.reflect.TypeRepr): Expr[InputType[?]] = {
    val leaves = GraphQLPlanner.leavesOf(GraphQLPlanner.fieldsOf(tpe), tpe, GraphQLDirection.Input) ++
      GraphQLPlanner.defaultsOf(List(tpe))
    bound(leaves, derivedInput[A](GraphQLPlanner.nameOf(tpe.typeSymbol)))
  }

  private def recordOutput[A: Type](using
    quotes: Quotes
  )(tpe: quotes.reflect.TypeRepr, derived: Expr[ObjectType[Any, A]]): Expr[OutputType[A]] = {
    import quotes.reflect.*
    val fields = GraphQLPlanner.fieldsOf(tpe)
    if (fields.isEmpty) {
      report.errorAndAbort(s"${tpe.show} has no fields, and a GraphQL object needs at least one")
    }
    GraphQLPlanner.checkContexts(fields, tpe, TypeRepr.of[Any])
    bound(GraphQLPlanner.leavesOf(fields, tpe, GraphQLDirection.Output), derived)
  }

  private def choiceInput[A: Type](using
    quotes: Quotes
  )(tpe: quotes.reflect.TypeRepr, cases: List[quotes.reflect.Symbol]): Expr[InputType[?]] = {
    GraphQLPlanner.checkWrapped(tpe)
    val leaves =
      GraphQLPlanner.leavesOf(cases.flatMap(child => GraphQLPlanner.fieldsOf(child.typeRef)), tpe, GraphQLDirection.Input) ++
        GraphQLPlanner.defaultsOf(cases.map(_.typeRef))
    val named  = cases.map(child => caseInput(GraphQLPlanner.caseNameOf(child), child.typeRef))
    val name   = Expr(GraphQLPlanner.nameOf(tpe.typeSymbol))
    val listed = Expr.ofList(named)
    bound(leaves, '{ GraphQLTypes.oneOfType[A]($name, () => $listed) })
  }

  private def choiceOutput[A: Type](using
    quotes: Quotes
  )(tpe: quotes.reflect.TypeRepr, cases: List[quotes.reflect.Symbol]): Expr[OutputType[A]] = {
    val leaves  =
      GraphQLPlanner.leavesOf(cases.flatMap(child => GraphQLPlanner.fieldsOf(child.typeRef)), tpe, GraphQLDirection.Output)
    val fields  = cases.flatMap(child => GraphQLPlanner.fieldsOf(child.typeRef))
    GraphQLPlanner.checkContexts(fields, tpe, quotes.reflect.TypeRepr.of[Any])
    val objects = cases.map(child => caseOutput(child.typeRef))
    val name    = Expr(GraphQLPlanner.nameOf(tpe.typeSymbol))
    val listed  = Expr.ofList(objects)
    bound(leaves, '{ GraphQLTypes.unionType[A]($name, () => $listed) })
  }

  private def caseInput(using quotes: Quotes)(name: String, tpe: quotes.reflect.TypeRepr): Expr[(String, InputType[?])] =
    tpe.asType match {
      case '[c] =>
        val derived = derivedInput[c](GraphQLPlanner.nameOf(tpe.typeSymbol))
        '{ (${ Expr(name) }, $derived) }
    }

  private def caseOutput(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr): Expr[ObjectType[Any, ?]] =
    tpe.asType match {
      case '[c] => '{ deriveObjectType[Any, c]() }
    }

  private def derivedInput[T: Type](name: String)(using Quotes): Expr[InputType[?]] =
    '{ deriveInputObjectType[T](InputObjectTypeName(${ Expr(GraphQLTypes.inputName(name)) })) }

  private def bound[R: Type](leaves: List[GraphQLLeaf], body: Expr[R])(using Quotes): Expr[R] =
    leaves.foldRight(body)((leaf, inner) => withGiven(leaf, inner))

  private def withGiven[R: Type](leaf: GraphQLLeaf, body: Expr[R])(using Quotes): Expr[R] =
    leaf.givenType match {
      case '[g] =>
        '{
          given g = ${ leaf.value.asExprOf[g] }
          $body
        }
    }

  private def unsupported(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr): Nothing = {
    import quotes.reflect.*
    report.errorAndAbort(
      s"${tpe.show} cannot derive a GraphQL handle: it must be a case class, a sealed trait, an enum or a @ValueType"
    )
  }
}
