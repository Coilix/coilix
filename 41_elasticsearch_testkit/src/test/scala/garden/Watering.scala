package dev.coilix.elasticsearch.testkit
package garden

import dev.coilix.annotation.Registered
import dev.coilix.elasticsearch.ElasticsearchDocument
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityDocument
import dev.coilix.entity.EntityType
import dev.coilix.entity.Partitioning
import dev.coilix.json.JsonObject

case class Watering(id: WateringId, litres: Int) extends Entity derives JsonObject {
  override type Self = Watering

  override type Id = WateringId
}

@Registered
object Watering extends EntityType[Watering, WateringId](WateringId) {

  override lazy val document: EntityDocument[Watering] = ElasticsearchDocument.derived[Watering]

  override def partitioning: Partitioning = Partitioning.Month

  override def cluster: String = "telemetry"
}
