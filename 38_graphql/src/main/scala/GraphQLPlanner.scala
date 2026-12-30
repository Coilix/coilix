package dev.coilix.graphql

import dev.coilix.annotation.Discriminator
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.annotation.TypeName
import dev.coilix.annotation.ValueType
import dev.coilix.common.edit.EditOption
import dev.coilix.config.enums.EnumDefinition
import dev.coilix.json.EncoderObject
import dev.coilix.json.JsonCodecs
import io.circe.Encoder
import io.circe.Json
import sangria.macros.derive.GraphQLInputTypeLookup
import sangria.macros.derive.GraphQLOutputTypeLookup
import sangria.marshalling.ToInput
import sangria.schema.BigDecimalType
import sangria.schema.BigIntType
import sangria.schema.BooleanType
import sangria.schema.EnumType
import sangria.schema.FloatType
import sangria.schema.InputType
import sangria.schema.IntType
import sangria.schema.LongType
import sangria.schema.ScalarAlias
import sangria.schema.ScalarType
import sangria.schema.StringType
import scala.quoted.Expr
import scala.quoted.Quotes
import scala.quoted.Type
import scala.reflect.ClassTag

/**
 * Reads what the derivation of Sangria needs for a type: the [[dev.coilix.graphql.GraphQLLeaf]] types of its fields that it
 * cannot find on its own, the cases of a sealed type and their names. Fields of types with their own handle need nothing.
 */
private[graphql] object GraphQLPlanner {

  /** The leaves of the fields of `types`, each type once, for a handle of `root` in `direction`. */
  def leavesOf(using
    quotes: Quotes
  )(types: List[(quotes.reflect.TypeRepr, String)], root: quotes.reflect.TypeRepr, direction: GraphQLDirection): List[GraphQLLeaf] =
    types.flatMap((tpe, path) => fieldLeaves(tpe, root, direction, path)).foldLeft(List.empty[GraphQLLeaf])(distinct)

  /**
   * The writers of the default values of the fields of the case classes `owners`, which the derivation of Sangria shows as
   * the default values of the input fields.
   */
  def defaultsOf(using quotes: Quotes)(owners: List[quotes.reflect.TypeRepr]): List[GraphQLLeaf] =
    owners.flatMap(owner => defaultedOf(owner)).foldLeft(List.empty[GraphQLLeaf])(distinct)

  /**
   * Stops the derivation when a field of `types`, also inside an `Option` or a collection, has a
   * [[dev.coilix.graphql.ContextObject]] handle for another context than `context`, which is `Any` for an
   * [[dev.coilix.graphql.OutputObject]].
   */
  def checkContexts(using
    quotes: Quotes
  )(types: List[(quotes.reflect.TypeRepr, String)], root: quotes.reflect.TypeRepr, context: quotes.reflect.TypeRepr): Unit =
    types.foreach((tpe, path) => checkContext(elementOf(tpe), root, context, path))

  /** The types of the fields of the case class `tpe`, with their paths. */
  def fieldsOf(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr): List[(quotes.reflect.TypeRepr, String)] = {
    val symbol = tpe.typeSymbol
    symbol.caseFields.map(field => tpe.memberType(field) -> s"${nameOf(symbol)}.${field.name}")
  }

  /** The leaf of `tpe` itself when it is a value type, an enum without parameters or a built-in scalar. */
  def leafOf(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr, path: String): Option[GraphQLLeaf] =
    scalarLeaf(tpe).orElse(valueLeaf(tpe, path)).orElse(enumLeaf(tpe))

  /** Whether `tpe` is a case class, which Sangria derives as an object. */
  def isRecord(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr): Boolean = {
    import quotes.reflect.*
    val symbol = tpe.typeSymbol
    symbol.isClassDef && symbol.flags.is(Flags.Case) && !symbol.flags.is(Flags.Module)
  }

  /** The case classes of the sealed type `tpe`, or `None` when it is not sealed; a case object does not compile. */
  def casesOf(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr): Option[List[quotes.reflect.Symbol]] = {
    import quotes.reflect.*
    val symbol = tpe.typeSymbol
    val closed = symbol.flags.is(Flags.Sealed) || symbol.flags.is(Flags.Enum)
    Option.when(closed && symbol.children.nonEmpty)(symbol.children.map(child => checkedCase(tpe, child)))
  }

  /** The name of the case `child` in JSON, which the input object of its sealed type uses as the name of its field. */
  def caseNameOf(using quotes: Quotes)(child: quotes.reflect.Symbol): String = {
    import quotes.reflect.*
    child
      .getAnnotation(TypeRepr.of[TypeName].typeSymbol)
      .flatMap(annotation => firstText(annotation))
      .getOrElse(nameOf(child))
  }

  /** Stops the derivation of an input handle of a sealed type with `@Discriminator`, whose JSON GraphQL input cannot give. */
  def checkWrapped(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr): Unit = {
    import quotes.reflect.*
    val marker = TypeRepr.of[Discriminator].typeSymbol
    val symbol = tpe.typeSymbol
    if (symbol.hasAnnotation(marker) || symbol.declarations.exists(_.hasAnnotation(marker))) {
      report.errorAndAbort(
        List(
          s"${tpe.show} has @Discriminator, but GraphQL input gives a case as an object with one field named after it: derive",
          "an InputObject for a sealed type without @Discriminator, or an OutputObject only"
        ).mkString(" ")
      )
    }
  }

  /** The name of a type in GraphQL. */
  def nameOf(using quotes: Quotes)(symbol: quotes.reflect.Symbol): String =
    symbol.name.stripSuffix("$")

  /** The Sangria input type of `tpe`, for the inner value of an edit. */
  def inputTypeOf(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr, path: String): Expr[InputType[?]] = {
    import quotes.reflect.*
    tpe.asType match {
      case '[Option[a]] => optionalInput(TypeRepr.of[a], path)
      case '[List[a]]   => listInput(TypeRepr.of[a], path)
      case '[Vector[a]] => listInput(TypeRepr.of[a], path)
      case '[Seq[a]]    => listInput(TypeRepr.of[a], path)
      case '[t]         =>
        handleInput[t].orElse(leafOf(tpe, path).map(_.value)).fold(missing(tpe, GraphQLDirection.Input, path))(typedInput)
    }
  }

  private def defaultedOf(using quotes: Quotes)(owner: quotes.reflect.TypeRepr): List[GraphQLLeaf] = {
    val symbol = owner.typeSymbol
    symbol.caseFields.zipWithIndex.collect {
      case (field, index) if hasDefault(owner, index) => defaultLeaf(owner.memberType(field), s"${nameOf(symbol)}.${field.name}")
    }
  }

  private def defaultLeaf(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr, path: String): GraphQLLeaf =
    tpe.asType match {
      case '[t] =>
        val encoder = encoderOf[t](path)
        GraphQLLeaf(tpe.asType, Type.of[ToInput[t, Json]], '{ GraphQLTypes.toInput[t]($encoder) })
    }

  private def encoderOf[T: Type](path: String)(using quotes: Quotes): Expr[Encoder[T]] = {
    import quotes.reflect.*
    Expr.summon[Encoder[T]].getOrElse(builtEncoder[T](path))
  }

  @SuppressWarnings(Array("org.wartremover.warts.AsInstanceOf"))
  private def builtEncoder[T: Type](path: String)(using quotes: Quotes): Expr[Encoder[T]] = {
    import quotes.reflect.*
    val built = Type.of[T] match {
      case '[EditOption[a]] => '{ JsonCodecs.editEncoder[a](${ encoderOf[a](path) }) }
      case '[Option[a]]     => '{ Encoder.encodeOption[a](using ${ encoderOf[a](path) }) }
      case '[List[a]]       => '{ Encoder.encodeList[a](using ${ encoderOf[a](path) }) }
      case '[Vector[a]]     => '{ Encoder.encodeVector[a](using ${ encoderOf[a](path) }) }
      case '[Seq[a]]        => '{ Encoder.encodeSeq[a](using ${ encoderOf[a](path) }) }
      case _                => '{ EncoderObject.derived[T] }
    }
    built.asExprOf[Encoder[T]]
  }

  private def hasDefault(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr, index: Int): Boolean =
    tpe.typeSymbol.companionModule.declaredMethod(s"$$lessinit$$greater$$default$$${index + 1}").nonEmpty

  private def checkContext(using
    quotes: Quotes
  )(tpe: quotes.reflect.TypeRepr, root: quotes.reflect.TypeRepr, context: quotes.reflect.TypeRepr, path: String): Unit = {
    import quotes.reflect.*
    contextOf(tpe).filterNot(found => tpe =:= root || found =:= context).foreach { found =>
      report.errorAndAbort(
        List(
          s"$path of type ${tpe.show} reads the context ${found.show}, but the type around it is derived for the context",
          s"${context.show}: every field gets the one context of the query, so derive both types for the same context"
        ).mkString(" ")
      )
    }
  }

  private def contextOf(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr): Option[quotes.reflect.TypeRepr] = {
    import quotes.reflect.*
    val companion = tpe.typeSymbol.companionModule
    Option
      .when(companion.exists)(companion.termRef.baseType(TypeRepr.of[ContextObject[?, ?]].typeSymbol))
      .collect { case AppliedType(_, List(_, context)) => context }
  }

  private def elementOf(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr): quotes.reflect.TypeRepr = {
    import quotes.reflect.*
    tpe.asType match {
      case '[Option[a]] => elementOf(TypeRepr.of[a])
      case '[List[a]]   => elementOf(TypeRepr.of[a])
      case '[Vector[a]] => elementOf(TypeRepr.of[a])
      case '[Seq[a]]    => elementOf(TypeRepr.of[a])
      case '[Set[a]]    => elementOf(TypeRepr.of[a])
      case _            => tpe
    }
  }

  private def optionalInput(using quotes: Quotes)(inner: quotes.reflect.TypeRepr, path: String): Expr[InputType[?]] = {
    val innerType = inputTypeOf(inner, path)
    '{ GraphQLTypes.optionalInput($innerType) }
  }

  private def listInput(using quotes: Quotes)(inner: quotes.reflect.TypeRepr, path: String): Expr[InputType[?]] = {
    val innerType = inputTypeOf(inner, path)
    '{ GraphQLTypes.listInput($innerType) }
  }

  private def fieldLeaves(using
    quotes: Quotes
  )(tpe: quotes.reflect.TypeRepr, root: quotes.reflect.TypeRepr, direction: GraphQLDirection, path: String): List[GraphQLLeaf] = {
    import quotes.reflect.*
    tpe.asType match {
      case '[EditOption[a]]  => List(editLeaf(tpe, TypeRepr.of[a], direction, path))
      case '[Option[a]]      => fieldLeaves(TypeRepr.of[a], root, direction, path)
      case '[List[a]]        => fieldLeaves(TypeRepr.of[a], root, direction, s"$path[]")
      case '[Vector[a]]      => fieldLeaves(TypeRepr.of[a], root, direction, s"$path[]")
      case '[Seq[a]]         => fieldLeaves(TypeRepr.of[a], root, direction, s"$path[]")
      case '[Set[a]]         => setLeaves(TypeRepr.of[a], root, direction, path)
      case '[Map[?, ?]]      => report.errorAndAbort(s"$path is a Map, which GraphQL has no type for: use a List of entries")
      case _ if tpe =:= root => Nil
      case '[t]              => if (hasHandle[t](direction)) Nil else List(requiredLeaf(tpe, direction, path))
    }
  }

  private def setLeaves(using
    quotes:    Quotes
  )(
    element:   quotes.reflect.TypeRepr,
    root:      quotes.reflect.TypeRepr,
    direction: GraphQLDirection,
    path:      String
  ): List[GraphQLLeaf] = {
    import quotes.reflect.*
    if (direction == GraphQLDirection.Input) {
      report.errorAndAbort(s"$path is a Set, which GraphQL input reads only as a list: use a List or a Seq")
    }
    fieldLeaves(element, root, direction, s"$path[]")
  }

  private def requiredLeaf(using
    quotes: Quotes
  )(tpe: quotes.reflect.TypeRepr, direction: GraphQLDirection, path: String): GraphQLLeaf =
    leafOf(tpe, path).getOrElse(missing(tpe, direction, path))

  private def editLeaf(using
    quotes: Quotes
  )(tpe: quotes.reflect.TypeRepr, inner: quotes.reflect.TypeRepr, direction: GraphQLDirection, path: String): GraphQLLeaf = {
    import quotes.reflect.*
    if (direction == GraphQLDirection.Output) {
      report.errorAndAbort(s"$path is an EditOption, which describes a change and is only read: remove it from the output")
    }
    inner.asType match {
      case '[a] =>
        val innerType = inputTypeOf(inner, path)
        GraphQLLeaf(
          tpe.asType,
          Type.of[GraphQLInputTypeLookup[EditOption[a], Option[EditOption[a]]]],
          '{ GraphQLTypes.editLookup[a]($innerType) }
        )
    }
  }

  private def scalarLeaf(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr): Option[GraphQLLeaf] =
    tpe.asType match {
      case '[t] => scalarOf(tpe).map(scalar => GraphQLLeaf(tpe.asType, Type.of[ScalarType[t]], scalar))
    }

  private def scalarOf(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr): Option[Expr[ScalarType[?]]] = {
    import quotes.reflect.*
    List[(TypeRepr, Expr[ScalarType[?]])](
      TypeRepr.of[String]     -> '{ StringType },
      TypeRepr.of[Int]        -> '{ IntType },
      TypeRepr.of[Long]       -> '{ LongType },
      TypeRepr.of[Boolean]    -> '{ BooleanType },
      TypeRepr.of[Double]     -> '{ FloatType },
      TypeRepr.of[BigDecimal] -> '{ BigDecimalType },
      TypeRepr.of[BigInt]     -> '{ BigIntType }
    ).collectFirst { case (scalar, value) if tpe =:= scalar => value }
  }

  private def valueLeaf(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr, path: String): Option[GraphQLLeaf] = {
    import quotes.reflect.*
    Option.when(tpe.typeSymbol.hasAnnotation(TypeRepr.of[ValueType].typeSymbol))(valueOf(tpe, path))
  }

  private def valueOf(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr, path: String): GraphQLLeaf = {
    import quotes.reflect.*
    tpe.typeSymbol.primaryConstructor.paramSymss.flatten.filterNot(_.isTypeParam) match {
      case List(parameter) => valueWith(tpe, parameter.name, tpe.memberType(tpe.typeSymbol.fieldMember(parameter.name)), path)
      case _               => report.errorAndAbort(s"@ValueType ${tpe.show} at $path must have one constructor parameter")
    }
  }

  private def valueWith(using
    quotes: Quotes
  )(tpe: quotes.reflect.TypeRepr, field: String, inner: quotes.reflect.TypeRepr, path: String): GraphQLLeaf = {
    import quotes.reflect.*
    val scalar = scalarOf(inner).getOrElse(
      report.errorAndAbort(s"@ValueType ${tpe.show} at $path wraps ${inner.show}, which is not a GraphQL scalar")
    )
    tpe.asType match {
      case '[v] =>
        inner.asType match {
          case '[i] => aliasOf[v, i](field, scalar)
        }
    }
  }

  private def aliasOf[V: Type, I: Type](field: String, scalar: Expr[ScalarType[?]])(using quotes: Quotes): GraphQLLeaf = {
    import quotes.reflect.*
    val unwrap = '{ (value: V) => ${ Select.unique('value.asTerm, field).asExprOf[I] } }
    val create = '{ (value: I) => ${ created[V]('value) } }
    val alias  = '{ GraphQLTypes.valueType[V, I](${ scalar.asExprOf[ScalarType[I]] }, $unwrap, $create) }
    GraphQLLeaf(Type.of[V], Type.of[ScalarAlias[V, I]], alias)
  }

  private def enumLeaf(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr): Option[GraphQLLeaf] = {
    import quotes.reflect.*
    val symbol    = tpe.typeSymbol
    val annotated = symbol.hasAnnotation(TypeRepr.of[Enumerated].typeSymbol)
    val other     = TypeRepr.of[EnumOther].typeSymbol
    val cases     = symbol.children.filterNot(child => annotated && child.isClassDef && child.hasAnnotation(other))
    Option.when(symbol.flags.is(Flags.Enum) && cases.nonEmpty && cases.forall(!_.isClassDef))(
      enumWith(tpe, annotated, cases.map(_.name))
    )
  }

  private def enumWith(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr, annotated: Boolean, cases: List[String]): GraphQLLeaf = {
    import quotes.reflect.*
    tpe.asType match {
      case '[e] =>
        val companion  = Ref(tpe.typeSymbol.companionModule)
        val values     = cases.map(name => name -> Select.unique(companion, name).asExprOf[e])
        val tag        = Expr.summon[ClassTag[e]].getOrElse(report.errorAndAbort(s"No ClassTag for ${tpe.show}"))
        val definition =
          if (annotated) '{ JsonCodecs.annotatedEnum[e](using $tag) }
          else
            '{ JsonCodecs.plainEnum[e](${ Expr.ofList(values.map((name, value) => '{ (${ Expr(name) }, $value) })) })(using $tag) }
        val enumType   =
          enumExpr[e](Expr(nameOf(tpe.typeSymbol)), definition, Expr.ofList(values.map(_._2)))
        GraphQLLeaf(tpe.asType, Type.of[EnumType[e]], enumType)
    }
  }

  private def enumExpr[E: Type](name: Expr[String], definition: Expr[EnumDefinition], values: Expr[List[E]])(using
    Quotes
  ): Expr[EnumType[E]] =
    '{ GraphQLTypes.enumType[E]($name, $definition, $values) }

  private def hasHandle[T: Type](direction: GraphQLDirection)(using Quotes): Boolean =
    direction match {
      case GraphQLDirection.Input  => Expr.summon[InputObject[T]].isDefined
      case GraphQLDirection.Output => Expr.summon[GraphQLOutputTypeLookup[T]].isDefined
    }

  private def handleInput[T: Type](using Quotes): Option[Expr[Any]] =
    Expr.summon[InputObject[T]].map(handle => '{ $handle.inputType })

  private def typedInput(using quotes: Quotes)(value: Expr[Any]): Expr[InputType[?]] =
    value.asExprOf[InputType[?]]

  private def checkedCase(using
    quotes: Quotes
  )(tpe: quotes.reflect.TypeRepr, child: quotes.reflect.Symbol): quotes.reflect.Symbol = {
    import quotes.reflect.*
    if (!child.isClassDef || child.flags.is(Flags.Module)) {
      report.errorAndAbort(
        List(
          s"The case ${nameOf(child)} of ${tpe.show} has no fields, and a GraphQL case is an object with fields: give it a",
          "field, or make the type an enum without parameters"
        ).mkString(" ")
      )
    }
    child
  }

  private def firstText(using quotes: Quotes)(annotation: quotes.reflect.Term): Option[String] = {
    import quotes.reflect.*
    annotation match {
      case Apply(_, Literal(StringConstant(text)) :: _)                    => Some(text)
      case Apply(_, NamedArg("value", Literal(StringConstant(text))) :: _) => Some(text)
      case _                                                               => None
    }
  }

  private def created[T: Type](argument: Expr[Any])(using quotes: Quotes): Expr[T] = {
    import quotes.reflect.*
    val tpe = TypeRepr.of[T]
    New(Inferred(tpe)).select(tpe.typeSymbol.primaryConstructor).appliedTo(argument.asTerm).asExprOf[T]
  }

  private def distinct(found: List[GraphQLLeaf], leaf: GraphQLLeaf)(using quotes: Quotes): List[GraphQLLeaf] = {
    import quotes.reflect.*
    if (found.exists(other => reprOf(other.givenType) =:= reprOf(leaf.givenType))) found else found :+ leaf
  }

  private def reprOf(using quotes: Quotes)(tpe: Type[?]): quotes.reflect.TypeRepr = {
    import quotes.reflect.*
    tpe match {
      case '[t] => TypeRepr.of[t]
    }
  }

  private def missing(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr, direction: GraphQLDirection, path: String): Nothing = {
    import quotes.reflect.*
    val handle = direction match {
      case GraphQLDirection.Input  => "derives InputObject"
      case GraphQLDirection.Output => "derives OutputObject` or a companion extending `ContextObject"
    }
    report.errorAndAbort(
      List(
        s"$path of type ${tpe.show} has no GraphQL ${direction.toString.toLowerCase(java.util.Locale.ROOT)} type: give the",
        s"type a handle with `$handle`, or make it a @ValueType or an enum without parameters"
      ).mkString(" ")
    )
  }
}
