package com.example
package entities

import dev.coilix.annotation.Registered
import dev.coilix.elasticsearch.ElasticsearchDocument
import dev.coilix.entity.EntityCache
import dev.coilix.entity.EntityDocument
import dev.coilix.entity.EntityType
import dev.coilix.json.JsonObject
import scala.concurrent.duration.DurationInt

case class Product(id: ProductId, sku: String, name: String) extends Stocked derives JsonObject {
  override type Self = Product

  override type Id = ProductId
}

@Registered
object Product extends EntityType[Product, ProductId](ProductId) {

  override lazy val document: EntityDocument[Product] = ElasticsearchDocument.derived[Product]

  override def cache: Option[EntityCache] = Some(EntityCache(maxSize = 10000, ttl = 10.minutes))

  def of(sku: String, name: String): Product = Product(ProductId.ofKey(ProductId.BySku(sku)), sku, name)
}
