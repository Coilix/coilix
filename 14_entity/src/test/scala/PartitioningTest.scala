package dev.coilix.entity

import java.time.Instant
import munit.FunSuite

final class PartitioningTest extends FunSuite {

  private val newYearsEve = Instant.parse("2026-12-31T23:30:00Z")

  test("names the periods with suffixes that sort in their order") {
    assertEquals(
      Partitioning.values.toList.map(_.suffixOf(newYearsEve)),
      List(None, Some("2026-12-31"), Some("2026-W53"), Some("2026-12"), Some("2026-Q4"), Some("2026"))
    )
  }

  test("takes the week-based year of an ISO week") {
    assertEquals(Partitioning.Week.suffixOf(Instant.parse("2027-01-01T00:00:00Z")), Some("2026-W53"))
    assertEquals(Partitioning.Week.suffixOf(Instant.parse("2025-12-29T00:00:00Z")), Some("2026-W01"))
  }

  test("uses UTC") {
    assertEquals(Partitioning.Day.suffixOf(Instant.parse("2026-12-11T23:59:59Z")), Some("2026-12-11"))
  }

  test("tells partitioned and single indexes apart") {
    assertEquals((Partitioning.Single.partitioned, Partitioning.Month.partitioned), (false, true))
  }
}
