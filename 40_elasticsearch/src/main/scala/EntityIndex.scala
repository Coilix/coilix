package dev.coilix.elasticsearch

import dev.coilix.common.id.Identifier
import dev.coilix.entity.EntityType
import java.time.Instant

/**
 * The names of the indexes of an entity type in a cluster. Reads and searches go through the alias `<prefix>-<entity>`; a
 * type without partitions writes through the alias to its index `<alias>-v1`, and a partitioned type writes to the index of
 * the partition of the time in its identifier, `<alias>-<suffix>`, created from the index template of the alias.
 *
 * @param alias
 *   the alias of all indexes of the type
 */
case class EntityIndex(entityType: EntityType[?, ?], alias: String) {

  /** The index of the first version of a type without partitions. */
  def firstIndex: String = s"$alias-v1"

  /** The pattern of the indexes of the template of the alias. */
  def pattern: String = s"$alias-*"

  /** The name of the index template of the alias. */
  def template: String = alias

  /** The index that a document with `id` is written to and read from. */
  def indexOf(id: Identifier): String =
    id.createdAt.fold(alias)(indexAt)

  /** The index of a partition at `time`, or the alias without partitions. */
  def indexAt(time: Instant): String =
    entityType.partitioning.suffixOf(time).fold(alias)(suffix => s"$alias-$suffix")

  /** Whether the type is partitioned by time. */
  def partitioned: Boolean = entityType.partitioning.partitioned
}

/** The indexes of entity types. */
object EntityIndex {

  /** The indexes of `entityType` in the cluster of `client`. */
  def of(entityType: EntityType[?, ?], client: ElasticsearchClient): EntityIndex =
    EntityIndex(entityType, client.indexName(entityType.name))
}
