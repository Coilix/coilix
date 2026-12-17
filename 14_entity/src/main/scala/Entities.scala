package dev.coilix.entity

import dev.coilix.annotation.Registered
import dev.coilix.common.id.IdKind
import dev.coilix.common.registry.Registry

/**
 * The registry of entity types: every [[dev.coilix.entity.EntityType]] annotated with `@Registered`, named in kebab case,
 * such as `service-order`. A store checks [[dev.coilix.entity.Entities.errors]] when it starts.
 */
@Registered
object Entities extends Registry[EntityType[?, ?]](EntityType.keys) {

  /** The type with the name or the former name. */
  def named(name: String): Option[EntityType[?, ?]] =
    all.find(_.named(name))

  /** The problems of the registered types together: repeated type codes and names, and partitions without time. */
  def errors: List[EntityError] =
    errorsOf(all)

  /** The problems of `types` together. */
  def errorsOf(types: List[EntityType[?, ?]]): List[EntityError] =
    duplicateCodes(types) ++ duplicateNames(types) ++ partitionsWithoutTime(types)

  private def duplicateCodes(types: List[EntityType[?, ?]]): List[EntityError] =
    types.groupBy(_.typeCode.value).toList.sortBy(_._1).collect {
      case (code, same) if same.size > 1 => EntityError.DuplicateTypeCode(code, same.map(_.name).sorted)
    }

  private def duplicateNames(types: List[EntityType[?, ?]]): List[EntityError] =
    types
      .flatMap(namesOf)
      .groupMap(_._1)(_._2)
      .toList
      .sortBy(_._1)
      .collect { case (name, owners) if owners.distinct.sizeIs > 1 => EntityError.DuplicateName(name, owners.distinct.sorted) }

  private def namesOf(entityType: EntityType[?, ?])
    : List[(String, String)] = (entityType.name :: entityType.legacyNames).distinct.map(_ -> entityType.name)

  private def partitionsWithoutTime(types: List[EntityType[?, ?]]): List[EntityError] =
    types.filter(timeless).map(entityType => EntityError.PartitionedWithoutTime(entityType.name))

  private def timeless(entityType: EntityType[?, ?]): Boolean =
    entityType.partitioning.partitioned && entityType.idKind != IdKind.TimeOrdered
}
