package dev.coilix.entity

import dev.coilix.common.id.Bucket
import dev.coilix.common.id.IdKind
import dev.coilix.common.id.TypeCode
import dev.coilix.entity.garage.OrderId
import dev.coilix.entity.garage.OrderStatus
import dev.coilix.entity.garage.ServiceOrder
import dev.coilix.entity.garage.Vehicle
import dev.coilix.entity.garage.VinId
import java.time.Instant
import munit.CatsEffectSuite

final class EntityTypeTest extends CatsEffectSuite {

  test("names a type by its object in kebab case") {
    assertEquals((ServiceOrder.name, Vehicle.name), ("service-order", "vehicle"))
  }

  test("finds a type by its name and its former names") {
    assertEquals((Entities.named("service-order"), Entities.named("order")), (Some(ServiceOrder), Some(ServiceOrder)))
  }

  test("makes time-ordered identifiers of the type in the given bucket") {
    OrderId.newIdIn(Bucket(9)).map { id =>
      assertEquals(
        id.parts.map(parts => (parts.kind, parts.typeCode, parts.bucket)),
        Some((IdKind.TimeOrdered, TypeCode(12), Bucket(9)))
      )
      assert(id.createdAt.isDefined)
    }
  }

  test("makes the same identifier of the same key") {
    assertEquals(VinId.named("WVWZZZ1KZ6W000001"), VinId.named("WVWZZZ1KZ6W000001"))
    assertEquals(VinId.named("WVWZZZ1KZ6W000001").parts.map(_.kind), Some(IdKind.Deterministic))
  }

  test("reads only identifiers of its own type") {
    OrderId.newId.map { id =>
      assertEquals(OrderId.parse(id.value), Some(id))
      assertEquals(VinId.parse(id.value), None)
    }
  }

  test("takes the type code and the identifiers from the type of its identifiers") {
    assertEquals((ServiceOrder.typeCode, ServiceOrder.id("x")), (TypeCode(12), OrderId("x")))
  }

  test("keeps the class of its identifiers in the type and in the entity") {
    def idOf[E <: Entity, I <: EntityId.Of[E]](entityType: EntityType[E, I], entity: Entity.Identified[E, I]): (I, I)             =
      (entityType.id("x"), entity.id)
    val order:                                                                                                 (OrderId, OrderId) =
      idOf(ServiceOrder, ServiceOrder(OrderId("o"), "northside", None, OrderStatus.Open, Instant.EPOCH))
    assertEquals(order, (OrderId("x"), OrderId("o")))
  }

  test("reaches its type through its identifier") {
    val order = ServiceOrder(OrderId("o"), "northside", None, OrderStatus.Open, Instant.EPOCH)
    assertEquals((order.entityType, VinId("v").entityType), (ServiceOrder, Vehicle))
  }

  test("keeps the defaults of an entity type") {
    assertEquals(
      (Vehicle.cluster, Vehicle.cache, Vehicle.partitioning, Vehicle.documentFields),
      ("default", None, Partitioning.Single, true)
    )
    assertEquals(OrderId("x").bucket, None)
  }
}
