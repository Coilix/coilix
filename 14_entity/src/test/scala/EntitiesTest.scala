package dev.coilix.entity

import dev.coilix.entity.garage.Invoice
import dev.coilix.entity.garage.Reading
import dev.coilix.entity.garage.ServiceOrder
import dev.coilix.entity.garage.Vehicle
import munit.FunSuite

final class EntitiesTest extends FunSuite {

  test("has no errors in the registered types") {
    assertEquals(Entities.errors, Nil)
  }

  test("reports repeated type codes, repeated names and partitions without time") {
    assertEquals(
      Entities.errorsOf(List(ServiceOrder, Vehicle, Invoice, Reading)),
      List(
        EntityError.DuplicateTypeCode(12, List("invoice", "service-order")),
        EntityError.DuplicateName("order", List("invoice", "service-order")),
        EntityError.DuplicateName("vehicle", List("invoice", "vehicle")),
        EntityError.PartitionedWithoutTime("reading")
      )
    )
  }

  test("explains the errors") {
    assertEquals(
      EntityError.PartitionedWithoutTime("reading").text.toString.contains("reading"),
      true
    )
  }
}
