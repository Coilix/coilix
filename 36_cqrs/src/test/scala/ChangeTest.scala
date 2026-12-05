package dev.coilix.cqrs

import dev.coilix.cqrs.shop.Product
import munit.FunSuite

final class ChangeTest extends FunSuite {
  private val tea = Product("p1", "Tea", 5)

  test("tells the kind of change from the states before and after") {
    val natural = StateEquivalence.natural[Product]
    assertEquals(Change.of(None, Some(tea), natural).kind, ChangeKind.Created)
    assertEquals(Change.of(Some(tea), Some(tea.copy(price = 6)), natural).kind, ChangeKind.Updated)
    assertEquals(Change.of(Some(tea), None, natural).kind, ChangeKind.Deleted)
    assertEquals(Change.of(Some(tea), Some(tea), natural).kind, ChangeKind.NoChange)
    assertEquals(Change.of(Option.empty[Product], None, natural).kind, ChangeKind.NoChange)
  }

  test("compares states through the view of the equivalence") {
    val byName = StateEquivalence.by[Product, String](_.name)
    assertEquals(Change.of(Some(tea), Some(tea.copy(price = 9)), byName).hasChanged, false)
    assertEquals(Change.of(Some(tea), Some(tea.copy(name = "Coffee")), byName).hasChanged, true)
  }

  test("tells whether a part of the state differs") {
    val change = Change(Some(tea), Some(tea.copy(price = 6)), ChangeKind.Updated)
    assertEquals((change.differs(_.price), change.differs(_.name)), (true, false))
  }
}
