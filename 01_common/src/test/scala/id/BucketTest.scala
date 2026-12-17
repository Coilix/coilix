package dev.coilix.common
package id

import munit.FunSuite

final class BucketTest extends FunSuite {

  test("puts a bucket into one of a number of groups, the same for equal buckets") {
    assertEquals(Bucket(4000).among(16), 0)
    assertEquals(Bucket(4001).among(16), 1)
    assertEquals(Bucket(7).among(1), 0)
    intercept[IllegalArgumentException](Bucket(7).among(0))
  }

  test("gives equal keys the same bucket") {
    assertEquals(Bucket.ofKey("order-1"), Bucket.ofKey("order-1"))
    intercept[IllegalArgumentException](Bucket(Bucket.Count))
  }
}
