package dev.coilix.entity

import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.IsoFields

/**
 * How the documents of an entity type are split into indexes by time: each index holds the documents whose identifiers
 * were made in one period, in UTC. The suffix of an index sorts in the order of the periods.
 */
enum Partitioning {

  /** One index for all documents. */
  case Single

  /** One index a day, such as `2026-12-11`. */
  case Day

  /** One index an ISO week, such as `2026-W50`. */
  case Week

  /** One index a month, such as `2026-12`. */
  case Month

  /** One index a quarter, such as `2026-Q4`. */
  case Quarter

  /** One index a year, such as `2026`. */
  case Year

  /** The suffix of the index of documents made at `time`, or `None` without partitioning. */
  def suffixOf(time: Instant): Option[String] = {
    val date = time.atOffset(ZoneOffset.UTC).toLocalDate
    this match {
      case Single  => None
      case Day     => Some(date.toString)
      case Week    => Some(f"${date.get(IsoFields.WEEK_BASED_YEAR)}%04d-W${date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}%02d")
      case Month   => Some(f"${date.getYear}%04d-${date.getMonthValue}%02d")
      case Quarter => Some(f"${date.getYear}%04d-Q${date.get(IsoFields.QUARTER_OF_YEAR)}")
      case Year    => Some(f"${date.getYear}%04d")
    }
  }

  /** Whether the documents are split by time. */
  def partitioned: Boolean = this != Single
}
