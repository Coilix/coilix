package dev.coilix.common
package id

import java.time.Instant
import munit.FunSuite

final class IdCodecTest extends FunSuite {

  private val orders = TypeCode(12)

  private val random = Array.tabulate[Byte](13)(index => (index * 37 + 5).toByte)

  test("reads the kind, type, bucket and time of a time-ordered identifier") {
    val id = IdCodec.timeOrdered(orders, Bucket(4000), 1_765_400_000_123L, random)
    assertEquals(id.length, IdCodec.Length)
    assertEquals(
      IdCodec.decode(id),
      Some(IdParts(IdKind.TimeOrdered, orders, Bucket(4000), Some(Instant.ofEpochMilli(1_765_400_000_123L))))
    )
  }

  test("reads the kind, type and bucket of a deterministic identifier") {
    val id = IdCodec.deterministic(TypeCode(TypeCode.Max), Bucket(0), "key".getBytes)
    assertEquals(IdCodec.decode(id), Some(IdParts(IdKind.Deterministic, TypeCode(TypeCode.Max), Bucket(0), None)))
  }

  test("sorts time-ordered identifiers by the time they were made") {
    val earlier = IdCodec.timeOrdered(orders, Bucket(9), 1_000L, random)
    val later   = IdCodec.timeOrdered(orders, Bucket(1), 1_001L, Array.fill[Byte](13)(0))
    assert(earlier < later, s"$earlier should sort before $later")
  }

  test("does not show the type code as a common prefix") {
    val first  = IdCodec.timeOrdered(orders, Bucket(1), 5L, random)
    val second = IdCodec.timeOrdered(orders, Bucket(1), 5L, random.map(byte => (byte + 1).toByte))
    assertNotEquals(
      first.slice(IdCodec.CoreLength, IdCodec.CoreLength + 3),
      second.slice(IdCodec.CoreLength, IdCodec.CoreLength + 3)
    )
  }

  test("rejects text that is not an identifier") {
    assertEquals(IdCodec.decode("not-an-identifier"), None)
    assertEquals(IdCodec.decode(s"${"0" * IdCodec.Length}!"), None)
  }

  test("rejects an identifier with one character changed") {
    val id      = IdCodec.timeOrdered(orders, Bucket(77), 42L, random)
    val changed = id.updated(3, if (id.charAt(3) == 'a') 'b' else 'a')
    assertEquals(IdCodec.decode(changed), None)
  }

  test("writes an untyped identifier as the core of a time-ordered identifier") {
    val core = IdCodec.core(42L, random)
    assertEquals(core.length, IdCodec.CoreLength)
    assertEquals(IdCodec.timeOrdered(orders, Bucket(3), 42L, random).take(IdCodec.CoreLength), core)
  }
}
