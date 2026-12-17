package dev.coilix.entity

import scala.annotation.StaticAnnotation

/**
 * Marks a field of an entity as a date read in any of `patterns`, which must match how the JSON of the entity writes the
 * field. On a time, such as `Instant`, it only sets the formats; on a text or a number it also makes the field a date, such as
 * a `Long` of milliseconds since the epoch:
 *
 * ```scala
 * case class Reading(
 *   @DateFormat(DateFormat.EpochMillis) takenAt: Long,
 *   @DateFormat(DateFormat.StrictDateTime, DateFormat.EpochMillis) receivedAt: String,
 *   @DateFormat("yyyy-MM-dd HH:mm") shift: String
 * )
 * ```
 *
 * The patterns are the constants of [[dev.coilix.entity.DateFormat$]] or patterns of the store, given as literals. Without the
 * annotation, times and dates are written in ISO 8601, which the store reads by default.
 *
 * @param patterns
 *   the formats, tried in their order
 */
final class DateFormat(patterns: String*) extends StaticAnnotation

/** The common formats of dates of the store, for [[dev.coilix.entity.DateFormat]]. */
object DateFormat {

  /** Milliseconds since the epoch, as a number or a text. */
  inline val EpochMillis = "epoch_millis"

  /** Seconds since the epoch, as a number or a text. */
  inline val EpochSecond = "epoch_second"

  /** A date with an optional time in ISO 8601, such as `2026-12-11` or `2026-12-11T10:15:30Z`. */
  inline val StrictDateOptionalTime = "strict_date_optional_time"

  /** A date and a time with milliseconds and a zone in ISO 8601, such as `2026-12-11T10:15:30.000Z`. */
  inline val StrictDateTime = "strict_date_time"

  /** A date and a time without milliseconds in ISO 8601, such as `2026-12-11T10:15:30Z`. */
  inline val StrictDateTimeNoMillis = "strict_date_time_no_millis"

  /** A date in ISO 8601, such as `2026-12-11`. */
  inline val StrictDate = "strict_date"

  /** A date without separators, such as `20261211`. */
  inline val BasicDate = "basic_date"

  /** A date and a time without separators, such as `20261211T101530.000Z`. */
  inline val BasicDateTime = "basic_date_time"

  /** A year and a month, such as `2026-12`. */
  inline val StrictYearMonth = "strict_year_month"

  /** The default of the store: a date with an optional time in ISO 8601, or milliseconds since the epoch. */
  inline val Default = "strict_date_optional_time||epoch_millis"
}
