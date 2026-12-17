package com.example
package entities

import dev.coilix.annotation.Registered
import dev.coilix.common.id.IdKind
import dev.coilix.elasticsearch.ElasticsearchDocument
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityCache
import dev.coilix.entity.EntityDocument
import dev.coilix.entity.EntityType
import dev.coilix.json.JsonObject
import scala.concurrent.duration.DurationInt

case class Product(id: ProductId, sku: String, name: String) extends Entity derives JsonObject {
  override type Self = Product

  override type Id = ProductId
}

@Registered
object Product extends EntityType[Product, ProductId](ProductId) {

  override lazy val document: EntityDocument[Product] = ElasticsearchDocument.derived[Product]

  override def idKind: IdKind = IdKind.Deterministic

  override def cache: Option[EntityCache] = Some(EntityCache(maxSize = 10000, ttl = 10.minutes))

  def of(sku: String, name: String): Product = Product(ProductId.ofKey(sku), sku, name)
}
