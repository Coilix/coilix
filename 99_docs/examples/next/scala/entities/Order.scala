package com.example
package entities

import dev.coilix.annotation.Registered
import dev.coilix.elasticsearch.ElasticsearchDocument
import dev.coilix.entity.AccessNode
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityDocument
import dev.coilix.entity.EntityType
import dev.coilix.entity.SearchField
import dev.coilix.entity.Text
import dev.coilix.json.JsonObject

case class Order(
  id:         OrderId,
  number:     Long,
  shop:       String,
  placedBy:   String,
  @Text note: String,
  status:     OrderStatus,
  lines:      List[OrderLine]
) extends Entity derives JsonObject {
  override type Self = Order

  override type Id = OrderId
}

@Registered
object Order extends EntityType[Order, OrderId](OrderId) {

  val number: SearchField[Long] = SearchField("number")

  val placedBy: SearchField[String] = SearchField("placedBy")

  val note: SearchField[String] = SearchField("note")

  val status: SearchField[OrderStatus] = SearchField("status")

  override lazy val document: EntityDocument[Order] = ElasticsearchDocument.derived[Order]

  override def owner(order: Order): Option[AccessNode] = Some(AccessNode(order.shop))
}
