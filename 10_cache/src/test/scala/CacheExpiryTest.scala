package dev.coilix.cache

import munit.FunSuite
import scala.concurrent.duration.DurationInt

final class CacheExpiryTest extends FunSuite {

  test("has no limit without a time to live") {
    assertEquals(CacheExpiry[String, Int](CacheSettings(), _ => None).nanosOf(1), Long.MaxValue)
  }

  test("treats a time to live that already passed as zero") {
    assertEquals(CacheExpiry[String, Int](CacheSettings(), _ => Some((-1).second)).nanosOf(1), 0L)
  }

  test("keeps the current time on read without refresh-on-access") {
    val expiry = CacheExpiry[String, Int](CacheSettings(timeToLive = Some(1.second)), _ => None)
    assertEquals(expiry.expireAfterRead("a", 1, 0, 9), 9L)
  }
}
