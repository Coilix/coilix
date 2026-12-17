package dev.coilix.elasticsearch

import dev.coilix.common.i18n.Message
import dev.coilix.common.i18n.Translatable

/** Why the clusters, or the indexes of entities and sequences, do not let the application start. */
enum ElasticsearchStartupError extends Translatable {

  /** An entity type or a sequence names a cluster that `coilix.elasticsearch.clusters` does not configure. */
  case UnknownCluster(user: String, cluster: String, configured: List[String])

  /** The pool of connections of a cluster cannot hold the reads and writes it lets run at the same time. */
  case TooFewConnections(cluster: String, maxTotal: Int, needed: Int)

  /** The alias of an entity type has no index yet; the installer creates it. */
  case MissingIndex(entity: String, alias: String)

  /** The indexes of an entity type lack fields of its type; the installer adds them. */
  case MissingFields(entity: String, alias: String, fields: List[String])

  /** Fields of the indexes of an entity type have updatable settings other than the type of the entity; the installer updates them. */
  case OutdatedFields(entity: String, alias: String, fields: List[String])

  /**
   * Fields of the indexes of an entity type have a type or another setting that an existing index keeps, such as `index` or
   * `analyzer`, other than the type of the entity; only a reindex changes them.
   */
  case ConflictingFields(entity: String, alias: String, conflicts: List[FieldConflict])

  /** A cluster used by sequences has no index for their counters; the installer creates it. */
  case MissingSequenceIndex(cluster: String, index: String)

  override def text: Message =
    this match {
      case error: UnknownCluster       => ElasticsearchMessages.unknownCluster(error)
      case error: TooFewConnections    => ElasticsearchMessages.tooFewConnections(error)
      case error: MissingIndex         => ElasticsearchMessages.missingIndex(error)
      case error: MissingFields        => ElasticsearchMessages.missingFields(error)
      case error: OutdatedFields       => ElasticsearchMessages.outdatedFields(error)
      case error: ConflictingFields    => ElasticsearchMessages.conflictingFields(error)
      case error: MissingSequenceIndex => ElasticsearchMessages.missingSequenceIndex(error)
    }
}
