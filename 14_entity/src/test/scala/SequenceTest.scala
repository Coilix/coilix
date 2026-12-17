package dev.coilix.entity

import dev.coilix.entity.garage.BatchNumbers
import dev.coilix.entity.garage.OrderNumbers
import dev.coilix.entity.garage.PlateNumbers
import munit.FunSuite

final class SequenceTest extends FunSuite {

  test("names sequences by their objects and registers them") {
    assertEquals(RegisteredSequences.keys, List("batch-numbers", "order-numbers", "plate-numbers"))
    assertEquals((OrderNumbers.name, OrderNumbers.scope, OrderNumbers.blockSize), ("order-numbers", SequenceScopeKind.PerTenant, 1))
  }

  test("keeps a counter for each scope the sequence needs") {
    assertEquals(BatchNumbers.counterKey(SequenceScope.tenant("north")), Some("batch-numbers"))
    assertEquals(OrderNumbers.counterKey(SequenceScope.tenant("north")), Some("order-numbers/north"))
    assertEquals(PlateNumbers.counterKey(SequenceScope.organization("north", "bay-1")), Some("plate-numbers/north/bay-1"))
  }

  test("has no counter when the scope lacks the tenant or the organization") {
    assertEquals(OrderNumbers.counterKey(SequenceScope.global), None)
    assertEquals(PlateNumbers.counterKey(SequenceScope.tenant("north")), None)
  }

  test("rejects a block size below 1") {
    intercept[IllegalArgumentException](new Sequence(blockSize = 0) {})
  }
}
