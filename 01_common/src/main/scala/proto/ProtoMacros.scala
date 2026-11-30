package dev.coilix.common
package proto

import scala.quoted.Expr
import scala.quoted.Quotes
import scala.quoted.Type

/**
 * Reads the [[dev.coilix.common.proto.ProtoNumber]]s of a case class or an enum at compile time, in the order of its
 * parameters or cases, and stops the compilation when one is missing, repeated or outside the numbers protobuf allows.
 */
private[proto] object ProtoMacros {

  /** The numbers of the parameters of the case class `A`, or of the cases of the enum `A`. */
  inline def numbers[A]: List[Int] = ${ numbersOf[A] }

  private def numbersOf[A: Type](using quotes: Quotes): Expr[List[Int]] = {
    import quotes.reflect.*
    val owner     = TypeRepr.of[A].typeSymbol
    val annotated =
      if (owner.flags.is(Flags.Case) || owner.children.isEmpty) parametersOf(owner)
      else owner.children.map(child => child.name -> numberOf(child))
    val numbers   = annotated.map((name, number) => number.getOrElse(report.errorAndAbort(missing(owner.name, name))))
    problemOf(owner.name, annotated.map(_._1).zip(numbers)).foreach(report.errorAndAbort(_))
    Expr(numbers)
  }

  private def parametersOf(using quotes: Quotes)(owner: quotes.reflect.Symbol): List[(String, Option[Int])] = {
    val fields = owner.caseFields
    owner.primaryConstructor.paramSymss.flatten.filterNot(_.isTypeParam).map { parameter =>
      parameter.name -> numberOf(parameter).orElse(fields.find(_.name == parameter.name).flatMap(numberOf))
    }
  }

  private def numberOf(using quotes: Quotes)(symbol: quotes.reflect.Symbol): Option[Int] = {
    import quotes.reflect.*
    symbol.getAnnotation(TypeRepr.of[ProtoNumber].typeSymbol).collect {
      case Apply(_, List(Literal(IntConstant(number)))) => number
    }
  }

  private def missing(owner: String, name: String): String =
    s"$name of $owner has no @ProtoNumber; give each field and each case its number in protobuf"

  private def problemOf(owner: String, numbered: List[(String, Int)]): Option[String] = {
    val repeated =
      numbered.groupBy(_._2).collect { case (number, names) if names.size > 1 => s"$number (${names.map(_._1).mkString(", ")})" }
    val invalid  = numbered.collect {
      case (name, number) if number < 0 || number > ProtoWire.MaxFieldNumber || ProtoWire.ReservedNumbers.contains(number) =>
        s"$name = $number"
    }
    if (repeated.nonEmpty) Some(s"$owner repeats @ProtoNumber ${repeated.mkString(", ")}")
    else if (invalid.nonEmpty) Some(s"$owner has @ProtoNumber outside the numbers protobuf allows: ${invalid.mkString(", ")}")
    else None
  }
}
