package dev.coilix.web

/** One segment of a [[dev.coilix.web.PathTemplate]]. */
enum PathSegment {

  /** A segment that must equal the text. */
  case Literal(text: String)

  /** A segment whose value goes to the variable. */
  case Variable(name: String)

  /** The segment as written. */
  override def toString: String =
    this match {
      case Literal(text)  => text
      case Variable(name) => s"{$name}"
    }
}
