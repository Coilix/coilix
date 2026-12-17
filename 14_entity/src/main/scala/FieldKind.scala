package dev.coilix.entity

/** What a field of a document holds, which decides how a store indexes it. */
enum FieldKind {

  /** A text compared as a whole, such as a code, a name or an identifier. */
  case Keyword

  /** A text searched by its words, with its whole value compared through the subfield `keyword`. */
  case Text

  /** A whole number. */
  case Whole

  /** A decimal number. */
  case Decimal

  /** `true` or `false`. */
  case Flag

  /** A date or a point in time. */
  case Date

  /** An object whose fields are indexed as fields of the document, so a query of a list of them mixes their elements. */
  case Object

  /** A list of objects indexed one by one, so a nested query matches the fields of one element. */
  case Nested

  /** An object or a map whose keys are not known in advance, indexed as keywords of its values. */
  case Flattened
}
