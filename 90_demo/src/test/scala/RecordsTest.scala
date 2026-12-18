package dev.coilix.demo

import cats.effect.IO
import dev.coilix.demo.records.FaultRecord
import dev.coilix.demo.records.FaultRecordId
import dev.coilix.demo.records.ServiceOrder
import dev.coilix.demo.records.ServiceOrderId
import dev.coilix.demo.records.ServiceOrderLine
import dev.coilix.demo.records.ServiceOrderNumbers
import dev.coilix.demo.records.ServiceOrderStatus
import dev.coilix.demo.records.ServiceOrders
import dev.coilix.demo.records.VehicleRecord
import dev.coilix.demo.records.VehicleRecords
import dev.coilix.demo.records.WorkshopTree
import dev.coilix.elasticsearch.EntityIndex
import dev.coilix.elasticsearch.Mappings
import dev.coilix.elasticsearch.SharedFields
import dev.coilix.entity.Access
import dev.coilix.entity.AccessNode
import dev.coilix.entity.Entities
import dev.coilix.entity.EntityRepository
import dev.coilix.entity.Query
import dev.coilix.entity.RegisteredSequences
import dev.coilix.entity.RepositoryError
import dev.coilix.entity.SequenceScope
import dev.coilix.entity.Sort
import dev.coilix.entity.SortOrder
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixIOTestSetup.*
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite

final class RecordsTest extends CatsEffectSuite with CoilixIOSuite {

  private val workshop = CoilixTestSetup.forApplication[DemoApplication.type]

  private val order =
    ServiceOrder(
      ServiceOrderId("o-1"),
      7,
      VehicleRecord.idOf(TestWorkshop.golfVin),
      "Northside Garage",
      Some("city-taxi"),
      "Brakes squeal",
      Some("K-12"),
      ServiceOrderStatus.Open,
      Nil
    )

  test("registers the entity types and the sequence of the records without conflicts of names and codes") {
    assertEquals(Entities.all.map(_.name).sorted, List("fault-reading", "service-order", "vehicle"))
    assertEquals((Entities.errors, RegisteredSequences.all), (Nil, List(ServiceOrderNumbers)))
  }

  test("maps the fields of the records with their annotations") {
    val kinds  = Entities.all.flatMap(entityType =>
      Mappings.shapes(entityType.document.fields).map((path, shape) => s"${entityType.name}.$path" -> shape.kind)
    ).toMap
    val fields = List("service-order.complaint", "service-order.lines", "service-order.vehicle", "vehicle.vin")
    assertEquals(fields.flatMap(kinds.get), List("text", "nested", "keyword", "keyword"))
    assertEquals(kinds.get("fault-reading.readAt"), Some("date"))
  }

  test("searches the orders and the faults of a vehicle together by the field they share, but not by a field of orders") {
    val history = VehicleRecords.historyOf(TestWorkshop.golfVin)
    val byTime  = history.copy(sort = List(Sort("readAt", SortOrder.Ascending)))
    assertEquals(VehicleRecords.entryTypes.map(_.name), List("service-order", "fault-reading"))
    assertEquals(
      (SharedFields.unshared(VehicleRecords.entryTypes, history), SharedFields.unshared(VehicleRecords.entryTypes, byTime)),
      (None, Some(RepositoryError.FieldNotShared("readAt", List("service-order"))))
    )
    assertEquals(SharedFields.pathsOf(history), List("vehicle", "document.id"))
  }

  test(
    "gives a vehicle the same record on every replica and puts a fault into the index of its month and the bucket of the record"
  ) {
    val index  = EntityIndex(FaultRecord, "northside-fault-reading")
    val record = VehicleRecord.idOf(TestWorkshop.golfVin)
    FaultRecordId.newIdRoutedBy(record).map { id =>
      assertEquals(id.bucket, record.bucket)
      assertEquals(VehicleRecord.idOf(TestWorkshop.golfVin), record)
      assertNotEquals(VehicleRecord.idOf(TestWorkshop.golfVin), VehicleRecord.idOf(TestWorkshop.octaviaVin))
      assertEquals(Some(index.indexOf(id)), id.createdAt.map(index.indexAt))
      assert(index.indexOf(id).matches("northside-fault-reading-\\d{4}-\\d{2}"), index.indexOf(id))
    }
  }

  test("shows an order to its workshop, the group above it and the fleet operator") {
    val garage = AccessNode("Northside Garage")
    val group  = AccessNode("northside-group")
    val taxi   = AccessNode("city-taxi")
    WorkshopTree(group, Set(garage)).accessOf(ServiceOrder, order).map(access =>
      assertEquals(access, Access(Some(garage), List(group, garage), Set(taxi), Set(taxi)))
    )
  }

  test("writes an order with its lines, reads it back and sums the lines") {
    val full = order.add(ServiceOrderLine("pad", 4, BigDecimal(20))).add(ServiceOrderLine("labour", 1, BigDecimal(60))).completed
    assertEquals(ServiceOrder.document.read(ServiceOrder.document.write(full)), Right(full))
    assertEquals((full.total, full.status), (BigDecimal(140), ServiceOrderStatus.Completed))
  }

  test("compares the part and the quantity inside one line, and counts the numbers for each workshop") {
    assertEquals(
      ServiceOrder.withPart("pad", 2),
      Query.Nested("lines", ServiceOrder.part === "pad" && ServiceOrder.quantity >= 2)
    )
    assertEquals(
      ServiceOrderNumbers.counterKey(SequenceScope.tenant("Northside Garage")),
      Some("service-order-numbers/Northside Garage")
    )
  }

  coilixTest("starts without Elasticsearch and leaves the records out", workshop) {
    IO(assertEquals((beanOption[EntityRepository], beanOption[ServiceOrders]), (None, None)))
  }

  test("does not start with fewer connections than the requests it lets run at the same time") {
    workshop
      .withIORuntime(munitIORuntime)
      .withProfiles("elasticsearch")
      .withProperties("coilix.elasticsearch.clusters.default.connections.max-total" -> "10")
      .resource
      .use_
      .attempt
      .map { started =>
        val messages = List.unfold(started.left.toOption)(_.map(error => (error.getMessage, Option(error.getCause))))
        assert(messages.exists(_.contains("Elasticsearch clusters cannot be opened")), messages.toString)
      }
  }
}
