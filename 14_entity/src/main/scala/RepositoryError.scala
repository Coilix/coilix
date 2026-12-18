package dev.coilix.entity

import dev.coilix.common.i18n.Message
import dev.coilix.common.i18n.Translatable

/** Why a repository did not read or write a document; a failure of the store itself fails the `IO`. */
enum RepositoryError extends Translatable {

  /** No document of the type has the identifier. */
  case NotFound(entity: String, id: String)

  /** A document of the type with the identifier already exists. */
  case AlreadyExists(entity: String, id: String)

  /**
   * The document was changed since it was read: its revision is no longer `expected`.
   *
   * @param expected
   *   the revision of the read
   */
  case ConcurrentModification(entity: String, id: String, expected: Revision)

  /** A document to update or delete was not read from the store, so it has no revision to check. */
  case MissingRevision(entity: String, id: String)

  /** A page with an offset reaches beyond [[dev.coilix.entity.Page.MaxWindow]]. */
  case PageTooDeep(entity: String, from: Int, size: Int, limit: Int)

  /** A cursor was not made by the store or not for this order. */
  case InvalidCursor(entity: String, cursor: String)

  /** A search of several entity types names none. */
  case NoEntityTypes()

  /**
   * A search of several entity types names types of different clusters, which one request cannot search together.
   *
   * @param entities
   *   the names of the types
   * @param clusters
   *   the clusters of the types
   */
  case ClustersDiffer(entities: List[String], clusters: List[String])

  /**
   * A search of several entity types uses a field that some of them do not map, or map otherwise.
   *
   * @param entities
   *   the types without the field, or all of them when each has it, mapped differently
   */
  case FieldNotShared(field: String, entities: List[String])

  override def text: Message =
    this match {
      case error: NotFound               => EntityMessages.notFound(error)
      case error: AlreadyExists          => EntityMessages.alreadyExists(error)
      case error: ConcurrentModification => EntityMessages.concurrentModification(error)
      case error: MissingRevision        => EntityMessages.missingRevision(error)
      case error: PageTooDeep            => EntityMessages.pageTooDeep(error)
      case error: InvalidCursor          => EntityMessages.invalidCursor(error)
      case error: NoEntityTypes          => EntityMessages.noEntityTypes(error)
      case error: ClustersDiffer         => EntityMessages.clustersDiffer(error)
      case error: FieldNotShared         => EntityMessages.fieldNotShared(error)
    }
}
