package dev.coilix.common
package id

import java.time.Instant
import java.util.UUID
import munit.FunSuite

final class CanonicalKeyTest extends FunSuite {

  private case class Shop(value: String) derives CanonicalKey

  private case class OrderKey(shop: Shop, number: Long, tags: Set[String]) derives CanonicalKey

  private case class OtherKey(shop: Shop, number: Long, tags: Set[String]) derives CanonicalKey

  private enum Channel derives CanonicalKey {
    case Web
    case Shop(code: Int)
  }

  private def bytesOf[A](value: A)(using key: CanonicalKey[A]): List[Byte] =
    key.bytes(value).toList

  test("gives the same bytes for equal keys") {
    assertEquals(bytesOf(OrderKey(Shop("gdynia"), 7, Set("a", "b"))), bytesOf(OrderKey(Shop("gdynia"), 7, Set("b", "a"))))
  }

  test("gives different bytes for types with the same fields") {
    assertNotEquals(bytesOf(OrderKey(Shop("gdynia"), 7, Set.empty)), bytesOf(OtherKey(Shop("gdynia"), 7, Set.empty)))
  }

  test("tells apart strings whose concatenation is equal") {
    assertNotEquals(bytesOf(("ab", "c")), bytesOf(("a", "bc")))
  }

  test("writes the case of an enum") {
    assertNotEquals(bytesOf[Channel](Channel.Web), bytesOf[Channel](Channel.Shop(1)))
    assertNotEquals(bytesOf[Channel](Channel.Shop(1)), bytesOf[Channel](Channel.Shop(2)))
    assertEquals(bytesOf[Channel](Channel.Shop(2)), bytesOf[Channel](Channel.Shop(2)))
  }

  test("ignores trailing zeros of decimals") {
    assertEquals(bytesOf(BigDecimal("1.0")), bytesOf(BigDecimal("1.00")))
    assertNotEquals(bytesOf(BigDecimal("1.0")), bytesOf(BigDecimal("1.01")))
  }

  test("writes maps independently of the order of entries") {
    assertEquals(bytesOf(Map("a" -> 1, "b" -> 2)), bytesOf(Map("b" -> 2, "a" -> 1)))
  }

  test("writes options, UUIDs and instants") {
    assertNotEquals(bytesOf(Option.empty[Int]), bytesOf(Option(0)))
    assertEquals(bytesOf(UUID(1L, 2L)).size, 16)
    assertNotEquals(bytesOf(Instant.ofEpochSecond(1, 1)), bytesOf(Instant.ofEpochSecond(1, 2)))
  }
}
