package dev.coilix.elasticsearch

import dev.coilix.annotation.ValueType
import dev.coilix.common.id.Identifier
import dev.coilix.entity.Analyzer
import dev.coilix.entity.DateFormat
import dev.coilix.entity.DocumentField
import dev.coilix.entity.FieldKind
import dev.coilix.entity.FieldMapping
import dev.coilix.entity.FieldSetting
import dev.coilix.entity.Flattened
import dev.coilix.entity.IgnoreAbove
import dev.coilix.entity.NotIndexed
import dev.coilix.entity.Text
import io.circe.parser.parse
import scala.quoted.Expr
import scala.quoted.Quotes
import scala.quoted.Type

/** Reads the fields of a document from the type of an entity at compile time. */
private[elasticsearch] object DocumentFieldsMacro {

  /** The fields of the case class `E`. */
  def fields[E: Type](using quotes: Quotes): Expr[List[DocumentField]] = {
    import quotes.reflect.*
    val tpe = TypeRepr.of[E]
    if (!tpe.typeSymbol.flags.is(Flags.Case)) {
      report.errorAndAbort(s"${tpe.show} cannot be a document: it must be a case class")
    }
    Expr.ofList(recordFields(tpe, List(tpe), tpe.typeSymbol.name).map(toExpr))
  }

  private def recordFields(using
    quotes: Quotes
  )(
    tpe:    quotes.reflect.TypeRepr,
    seen:   List[quotes.reflect.TypeRepr],
    path:   String
  ): List[DocumentField] = {
    import quotes.reflect.*
    val symbol     = tpe.typeSymbol
    val parameters = symbol.primaryConstructor.paramSymss.flatten.filter(_.isTerm)
    symbol.caseFields.map { field =>
      val terms    = field.annotations ++ parameters.find(_.name == field.name).toList.flatMap(_.annotations)
      val fullPath = s"$path.${field.name}"
      val settings = terms.flatMap(settingOf(_, fullPath))
      withSettings(fieldOf(field.name, tpe.memberType(field), terms.map(_.tpe), seen, fullPath), settings)
    }
  }

  private def withSettings(field: DocumentField, settings: List[FieldSetting]): DocumentField = {
    val dated = settings.exists(isDateFormat) && List(FieldKind.Keyword, FieldKind.Whole).contains(field.kind)
    if (settings.isEmpty) field else field.copy(kind = if (dated) FieldKind.Date else field.kind, settings = settings)
  }

  private def isDateFormat(setting: FieldSetting): Boolean =
    setting match {
      case FieldSetting.DateFormat(_) => true
      case _                          => false
    }

  private def settingOf(using quotes: Quotes)(annotation: quotes.reflect.Term, path: String): Option[FieldSetting] = {
    import quotes.reflect.*
    val tpe = annotation.tpe
    if (tpe =:= TypeRepr.of[DateFormat]) Some(FieldSetting.DateFormat(textsOf(annotation, path)))
    else if (tpe =:= TypeRepr.of[Analyzer]) Some(FieldSetting.Analyzer(textOf(annotation, path)))
    else if (tpe =:= TypeRepr.of[IgnoreAbove]) Some(FieldSetting.IgnoreAbove(numberOf(annotation, path)))
    else if (tpe =:= TypeRepr.of[FieldMapping]) Some(FieldSetting.Native(jsonOf(annotation, path)))
    else None
  }

  private def argumentsOf(using quotes: Quotes)(annotation: quotes.reflect.Term, path: String): List[quotes.reflect.Constant] = {
    import quotes.reflect.*
    annotation match {
      case Apply(_, arguments) => arguments.flatMap(spread).map(constantOf(_, annotation, path))
      case _                   => report.errorAndAbort(s"The annotation ${annotation.tpe.show} of $path needs arguments")
    }
  }

  private def spread(using quotes: Quotes)(argument: quotes.reflect.Term): List[quotes.reflect.Term] = {
    import quotes.reflect.*
    argument match {
      case NamedArg(_, value)            => spread(value)
      case Typed(Repeated(values, _), _) => values
      case Repeated(values, _)           => values
      case Inlined(_, Nil, value)        => spread(value)
      case value                         => List(value)
    }
  }

  private def constantOf(using
    quotes:     Quotes
  )(
    argument:   quotes.reflect.Term,
    annotation: quotes.reflect.Term,
    path:       String
  ): quotes.reflect.Constant = {
    import quotes.reflect.*
    argument match {
      case Literal(constant) => constant
      case other             =>
        other.tpe.widenTermRefByName.dealias match {
          case ConstantType(constant) => constant
          case _                      =>
            report.errorAndAbort(
              s"The annotation ${annotation.tpe.show} of $path needs literals or constants, such as DateFormat.EpochMillis"
            )
        }
    }
  }

  private def textOf(using quotes: Quotes)(annotation: quotes.reflect.Term, path: String): String =
    argumentsOf(annotation, path).map(_.value) match {
      case List(text: String) => text
      case _                  => quotes.reflect.report.errorAndAbort(s"The annotation of $path needs one text")
    }

  private def textsOf(using quotes: Quotes)(annotation: quotes.reflect.Term, path: String): String = {
    val texts = argumentsOf(annotation, path).map(_.value).collect { case text: String => text }
    if (texts.isEmpty) quotes.reflect.report.errorAndAbort(s"The annotation of $path needs at least one format")
    else texts.mkString("||")
  }

  private def jsonOf(using quotes: Quotes)(annotation: quotes.reflect.Term, path: String): String = {
    val json = textOf(annotation, path)
    if (parse(json).exists(_.isObject)) json
    else quotes.reflect.report.errorAndAbort(s"@FieldMapping of $path needs a JSON object: $json")
  }

  private def numberOf(using quotes: Quotes)(annotation: quotes.reflect.Term, path: String): Int =
    argumentsOf(annotation, path).map(_.value) match {
      case List(number: Int) => number
      case _                 => quotes.reflect.report.errorAndAbort(s"The annotation of $path needs one whole number")
    }

  private def fieldOf(using
    quotes:      Quotes
  )(
    name:        String,
    tpe:         quotes.reflect.TypeRepr,
    annotations: List[quotes.reflect.TypeRepr],
    seen:        List[quotes.reflect.TypeRepr],
    path:        String
  ): DocumentField = {
    import quotes.reflect.*
    val indexed = !annotations.exists(_ =:= TypeRepr.of[NotIndexed])
    tpe.dealias.asType match {
      case '[Option[a]]      => fieldOf(name, TypeRepr.of[a], annotations, seen, path)
      case '[List[a]]        => manyOf(name, TypeRepr.of[a], annotations, seen, path)
      case '[Vector[a]]      => manyOf(name, TypeRepr.of[a], annotations, seen, path)
      case '[Set[a]]         => manyOf(name, TypeRepr.of[a], annotations, seen, path)
      case '[Seq[a]]         => manyOf(name, TypeRepr.of[a], annotations, seen, path)
      case '[Map[String, a]] => DocumentField(name, FieldKind.Flattened, indexed)
      case _                 => singleOf(name, tpe, annotations, seen, path).copy(indexed = indexed)
    }
  }

  private def manyOf(using
    quotes:      Quotes
  )(
    name:        String,
    element:     quotes.reflect.TypeRepr,
    annotations: List[quotes.reflect.TypeRepr],
    seen:        List[quotes.reflect.TypeRepr],
    path:        String
  ): DocumentField = {
    import quotes.reflect.*
    val single = fieldOf(name, element, annotations, seen, s"$path[]")
    if (single.kind == FieldKind.Object && !annotations.exists(_ =:= TypeRepr.of[Flattened])) {
      single.copy(kind = FieldKind.Nested)
    } else {
      single
    }
  }

  private def singleOf(using
    quotes:      Quotes
  )(
    name:        String,
    tpe:         quotes.reflect.TypeRepr,
    annotations: List[quotes.reflect.TypeRepr],
    seen:        List[quotes.reflect.TypeRepr],
    path:        String
  ): DocumentField = {
    import quotes.reflect.*
    scalarOf(tpe, annotations)
      .map(DocumentField(name, _))
      .orElse(valueOf(name, tpe, annotations, seen, path))
      .orElse(Option.when(tpe <:< TypeRepr.of[Identifier])(DocumentField(name, FieldKind.Keyword)))
      .orElse(Option.when(namedCases(tpe))(DocumentField(name, FieldKind.Keyword)))
      .orElse(objectOf(name, tpe, seen, path))
      .getOrElse(report.errorAndAbort(s"$path of type ${tpe.show} has no field kind of a document"))
  }

  private def scalarOf(using
    quotes: Quotes
  )(tpe: quotes.reflect.TypeRepr, annotations: List[quotes.reflect.TypeRepr]): Option[FieldKind] = {
    import quotes.reflect.*
    val text = annotations.exists(_ =:= TypeRepr.of[Text])
    tpe.dealias.asType match {
      case '[String]                   => Some(if (text) FieldKind.Text else FieldKind.Keyword)
      case '[java.util.UUID]           => Some(FieldKind.Keyword)
      case '[Int]                      => Some(FieldKind.Whole)
      case '[Long]                     => Some(FieldKind.Whole)
      case '[Short]                    => Some(FieldKind.Whole)
      case '[Byte]                     => Some(FieldKind.Whole)
      case '[BigInt]                   => Some(FieldKind.Whole)
      case '[Double]                   => Some(FieldKind.Decimal)
      case '[Float]                    => Some(FieldKind.Decimal)
      case '[BigDecimal]               => Some(FieldKind.Decimal)
      case '[Boolean]                  => Some(FieldKind.Flag)
      case '[java.time.Instant]        => Some(FieldKind.Date)
      case '[java.time.LocalDate]      => Some(FieldKind.Date)
      case '[java.time.LocalDateTime]  => Some(FieldKind.Date)
      case '[java.time.OffsetDateTime] => Some(FieldKind.Date)
      case '[java.time.ZonedDateTime]  => Some(FieldKind.Date)
      case _                           => None
    }
  }

  private def valueOf(using
    quotes:      Quotes
  )(
    name:        String,
    tpe:         quotes.reflect.TypeRepr,
    annotations: List[quotes.reflect.TypeRepr],
    seen:        List[quotes.reflect.TypeRepr],
    path:        String
  ): Option[DocumentField] = {
    import quotes.reflect.*
    Option.when(tpe.typeSymbol.hasAnnotation(TypeRepr.of[ValueType].typeSymbol)) {
      tpe.typeSymbol.caseFields match {
        case List(inner) => fieldOf(name, tpe.memberType(inner), annotations, seen, path)
        case _           => report.errorAndAbort(s"@ValueType ${tpe.show} at $path must have one field")
      }
    }
  }

  private def namedCases(using quotes: Quotes)(tpe: quotes.reflect.TypeRepr): Boolean = {
    import quotes.reflect.*
    val symbol = tpe.typeSymbol
    symbol.flags.is(Flags.Sealed) && symbol.children.nonEmpty && symbol.children.forall(child =>
      child.flags.is(Flags.Module) || child.isTerm || child.caseFields.isEmpty
    )
  }

  private def objectOf(using
    quotes: Quotes
  )(
    name:   String,
    tpe:    quotes.reflect.TypeRepr,
    seen:   List[quotes.reflect.TypeRepr],
    path:   String
  ): Option[DocumentField] = {
    import quotes.reflect.*
    val symbol = tpe.typeSymbol
    if (seen.exists(_ =:= tpe)) {
      report.errorAndAbort(s"$path refers to ${tpe.show} inside itself, which a document cannot describe")
    }
    if (symbol.flags.is(Flags.Case) && !symbol.flags.is(Flags.Module)) {
      Some(DocumentField(name, FieldKind.Object, fields = recordFields(tpe, tpe :: seen, path)))
    } else if (symbol.flags.is(Flags.Sealed)) {
      Some(DocumentField(name, FieldKind.Object, fields = casesFields(tpe, seen, path)))
    } else {
      None
    }
  }

  private def casesFields(using
    quotes: Quotes
  )(
    tpe:    quotes.reflect.TypeRepr,
    seen:   List[quotes.reflect.TypeRepr],
    path:   String
  ): List[DocumentField] = {
    import quotes.reflect.*
    tpe.typeSymbol.children
      .filter(child => child.flags.is(Flags.Case) && !child.flags.is(Flags.Module) && child.isClassDef)
      .flatMap(child => recordFields(child.typeRef, tpe :: seen, path))
      .foldLeft(List.empty[DocumentField])((fields, field) => if (fields.exists(_.name == field.name)) fields else fields :+ field)
  }

  private def toExpr(field: DocumentField)(using quotes: Quotes): Expr[DocumentField] =
    '{
      DocumentField(
        ${ Expr(field.name) },
        FieldKind.valueOf(${ Expr(field.kind.toString) }),
        ${ Expr(field.indexed) },
        ${ Expr.ofList(field.fields.map(toExpr)) },
        ${ Expr.ofList(field.settings.map(settingExpr)) }
      )
    }

  private def settingExpr(setting: FieldSetting)(using quotes: Quotes): Expr[FieldSetting] =
    setting match {
      case FieldSetting.DateFormat(pattern) => '{ FieldSetting.DateFormat(${ Expr(pattern) }) }
      case FieldSetting.Analyzer(name)      => '{ FieldSetting.Analyzer(${ Expr(name) }) }
      case FieldSetting.IgnoreAbove(length) => '{ FieldSetting.IgnoreAbove(${ Expr(length) }) }
      case FieldSetting.Native(json)        => '{ FieldSetting.Native(${ Expr(json) }) }
    }
}
