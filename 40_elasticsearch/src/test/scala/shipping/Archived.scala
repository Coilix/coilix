package dev.coilix.elasticsearch
package shipping

import dev.coilix.annotation.ValueType
import dev.coilix.common.id.TimeOrderedIdType
import dev.coilix.common.id.TypeCode
import dev.coilix.entity.EntityDocument
import dev.coilix.entity.EntityId
import dev.coilix.entity.EntityType
import dev.coilix.json.JsonObject

@ValueType
case class ArchivedId(value: String) extends AnyVal with EntityId {
  override type Target = Archived

  override def entityType: EntityType[Archived, ArchivedId] = Archived
}

object ArchivedId extends TimeOrderedIdType[ArchivedId](TypeCode(44))

case class Archived(id: ArchivedId, depot: String) extends Routed derives JsonObject {
  override type Self = Archived

  override type Id = ArchivedId
}

object Archived extends EntityType[Archived, ArchivedId](ArchivedId) {

  override lazy val document: EntityDocument[Archived] = ElasticsearchDocument.derived[Archived]

  override def cluster: String = "archive"
}
