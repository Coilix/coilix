package dev.coilix.entity

import dev.coilix.annotation.Registered
import dev.coilix.common.i18n.MessageCatalog
import dev.coilix.common.i18n.MessageTemplate

/** The messages of entities and repositories, with keys under `coilix.entity`. */
@Registered
object EntityMessages extends MessageCatalog("coilix.entity") {

  /** The message of [[dev.coilix.entity.EntityError.DuplicateTypeCode]]. */
  val duplicateTypeCode: MessageTemplate[EntityError.DuplicateTypeCode] =
    MessageTemplate[EntityError.DuplicateTypeCode]("Entity types %s have the same type code %s")(
      _.entities.mkString(", "),
      _.code.toString
    )

  /** The message of [[dev.coilix.entity.EntityError.DuplicateName]]. */
  val duplicateName: MessageTemplate[EntityError.DuplicateName] =
    MessageTemplate[EntityError.DuplicateName]("Entity types %s use the same name %s")(_.entities.mkString(", "), _.name)

  /** The message of [[dev.coilix.entity.EntityError.PartitionedWithoutTime]]. */
  val partitionedWithoutTime: MessageTemplate[EntityError.PartitionedWithoutTime] =
    MessageTemplate[EntityError.PartitionedWithoutTime](
      "Entity type %s is partitioned by time, so its identifiers must be time-ordered"
    )(_.entity)

  /** The message of [[dev.coilix.entity.RepositoryError.NotFound]]. */
  val notFound: MessageTemplate[RepositoryError.NotFound] =
    MessageTemplate[RepositoryError.NotFound]("There is no %s %s")(_.entity, _.id)

  /** The message of [[dev.coilix.entity.RepositoryError.AlreadyExists]]. */
  val alreadyExists: MessageTemplate[RepositoryError.AlreadyExists] =
    MessageTemplate[RepositoryError.AlreadyExists]("%s %s already exists")(_.entity, _.id)

  /** The message of [[dev.coilix.entity.RepositoryError.ConcurrentModification]]. */
  val concurrentModification: MessageTemplate[RepositoryError.ConcurrentModification] =
    MessageTemplate[RepositoryError.ConcurrentModification]("%s %s was changed by someone else since version %s was read")(
      _.entity,
      _.id,
      _.expected.version.toString
    )

  /** The message of [[dev.coilix.entity.RepositoryError.MissingRevision]]. */
  val missingRevision: MessageTemplate[RepositoryError.MissingRevision] =
    MessageTemplate[RepositoryError.MissingRevision]("%s %s was not read from the store, so it cannot be changed")(
      _.entity,
      _.id
    )

  /** The message of [[dev.coilix.entity.RepositoryError.PageTooDeep]]. */
  val pageTooDeep: MessageTemplate[RepositoryError.PageTooDeep] =
    MessageTemplate[RepositoryError.PageTooDeep](
      "A page of %s from %s of %s documents reaches beyond %s; read further pages with a cursor"
    )(_.entity, _.from.toString, _.size.toString, _.limit.toString)

  /** The message of [[dev.coilix.entity.RepositoryError.InvalidCursor]]. */
  val invalidCursor: MessageTemplate[RepositoryError.InvalidCursor] =
    MessageTemplate[RepositoryError.InvalidCursor]("The cursor %s is not a cursor of %s")(_.cursor, _.entity)

  /** The message of [[dev.coilix.entity.RepositoryError.NoEntityTypes]]. */
  val noEntityTypes: MessageTemplate[RepositoryError.NoEntityTypes] =
    MessageTemplate[RepositoryError.NoEntityTypes]("A search of several entity types names no type")()

  /** The message of [[dev.coilix.entity.RepositoryError.ClustersDiffer]]. */
  val clustersDiffer: MessageTemplate[RepositoryError.ClustersDiffer] =
    MessageTemplate[RepositoryError.ClustersDiffer](
      "Entity types %s are in different clusters %s, so one search cannot read them together"
    )(_.entities.mkString(", "), _.clusters.mkString(", "))

  /** The message of [[dev.coilix.entity.RepositoryError.FieldNotShared]]. */
  val fieldNotShared: MessageTemplate[RepositoryError.FieldNotShared] =
    MessageTemplate[RepositoryError.FieldNotShared](
      "Entity types %s lack the field %s or map it differently, so one search cannot use it for all of them"
    )(_.entities.mkString(", "), _.field)
}
