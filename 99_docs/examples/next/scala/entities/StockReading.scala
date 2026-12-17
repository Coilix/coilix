package com.example
package entities

import dev.coilix.annotation.Registered
import dev.coilix.elasticsearch.ElasticsearchDocument
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityDocument
import dev.coilix.entity.EntityType
import dev.coilix.entity.Partitioning
import dev.coilix.entity.SearchField
import dev.coilix.json.JsonObject

case class StockReading(id: StockReadingId, sku: String, pieces: Int) extends Entity derives JsonObject {
  override type Self = StockReading

  override type Id = StockReadingId
}

@Registered
object StockReading extends EntityType[StockReading, StockReadingId](StockReadingId) {

  val sku: SearchField[String] = SearchField("sku")

  override lazy val document: EntityDocument[StockReading] = ElasticsearchDocument.derived[StockReading]

  override def partitioning: Partitioning = Partitioning.Month
}
