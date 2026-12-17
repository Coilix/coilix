package dev.coilix.entity
package garage

import dev.coilix.annotation.Registered
import dev.coilix.entity.NoDocument
import java.time.Instant

case class ServiceOrder(id: OrderId, workshop: String, carrier: Option[String], status: OrderStatus, placedAt: Instant)
    extends Entity {
  override type Self = ServiceOrder

  override type Id = OrderId
}

@Registered
object ServiceOrder extends EntityType[ServiceOrder, OrderId](OrderId) {

  val status: SearchField[OrderStatus] = SearchField("status")

  val placedAt: SearchField[Instant] = SearchField("placedAt")

  val workshop: SearchField[String] = SearchField("workshop")

  override def document: EntityDocument[ServiceOrder] = NoDocument()

  override def owner(order: ServiceOrder): Option[AccessNode] = Some(AccessNode(order.workshop))

  override def participants(order: ServiceOrder): Set[AccessNode] = order.carrier.map(AccessNode(_)).toSet

  override def partitioning: Partitioning = Partitioning.Month

  override def legacyNames: List[String] = List("order")
}
