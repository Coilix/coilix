package dev.coilix.entity

import java.time.Instant

/**
 * A value compared with a field in a [[dev.coilix.entity.Query]]. A plain value converts to it where a field value is
 * expected, without importing `scala.language.implicitConversions`.
 */
into enum FieldValue {

  /** A text, such as a keyword or an identifier. */
  case Text(value: String)

  /** A whole number. */
  case Whole(value: Long)

  /** A decimal number. */
  case Decimal(value: BigDecimal)

  /** `true` or `false`. */
  case Flag(value: Boolean)

  /** A point in time. */
  case Time(value: Instant)
}

/** Conversions of plain values to field values. */
object FieldValue {

  /**
   * Turns every value with a [[dev.coilix.entity.FieldValueOf]], such as a text, a number, a time, an identifier or a case of
   * an enum, into a field value where one is expected:
   *
   * ```scala
   * Query.Term("status", "open") && Query.Term("year", 2026) && Query.Term("type", VehicleType.Van)
   * ```
   */
  given converted[A](using of: FieldValueOf[A]): Conversion[A, FieldValue] = of(_)
}
