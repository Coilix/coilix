package dev.coilix.elasticsearch.testkit
package garden

import dev.coilix.annotation.Registered
import dev.coilix.elasticsearch.ElasticsearchDocument
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityDocument
import dev.coilix.entity.EntityType
import dev.coilix.entity.SearchField
import dev.coilix.json.JsonObject

case class Plant(id: PlantId, species: String) extends Entity derives JsonObject {
  override type Self = Plant

  override type Id = PlantId
}

@Registered
object Plant extends EntityType[Plant, PlantId](PlantId) {

  val species: SearchField[String] = SearchField("species")

  override lazy val document: EntityDocument[Plant] = ElasticsearchDocument.derived[Plant]
}
