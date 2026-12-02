package dev.coilix.common

import scala.quoted.Expr
import scala.quoted.Quotes

/**
 * A place in the source code: the file and the line of the call that asked for it. A method takes it as a `using` parameter,
 * and the compiler fills in the place of each call.
 *
 * ```scala
 * def checked(value: Int)(using position: SourcePosition): Int = ...
 * checked(3) // position is the file and line of this call
 * ```
 */
case class SourcePosition(file: String, line: Int) {

  /** The file and line, such as `Accounts.scala:42`. */
  override def toString: String =
    s"$file:$line"
}

/** Gives the place of each call. */
object SourcePosition {

  /** The place of the call that needs a [[dev.coilix.common.SourcePosition]]. */
  inline given here: SourcePosition = ${ placeOf }

  private def placeOf(using quotes: Quotes): Expr[SourcePosition] = {
    import quotes.reflect.*
    val position = Position.ofMacroExpansion
    '{ SourcePosition(${ Expr(position.sourceFile.name) }, ${ Expr(position.startLine + 1) }) }
  }
}
