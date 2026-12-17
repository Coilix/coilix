package dev.coilix.elasticsearch

import dev.coilix.annotation.Registered
import dev.coilix.common.i18n.MessageCatalog
import dev.coilix.common.i18n.MessageTemplate

/** The messages of the Elasticsearch module, with keys under `coilix.elasticsearch`. */
@Registered
object ElasticsearchMessages extends MessageCatalog("coilix.elasticsearch") {

  /** The message of [[dev.coilix.elasticsearch.ElasticsearchStartupError.UnknownCluster]]. */
  val unknownCluster: MessageTemplate[ElasticsearchStartupError.UnknownCluster] =
    MessageTemplate[ElasticsearchStartupError.UnknownCluster](
      "%s uses the Elasticsearch cluster %s, which is not configured; configured clusters: %s"
    )(_.user, _.cluster, _.configured.mkString(", "))

  /** The message of [[dev.coilix.elasticsearch.ElasticsearchStartupError.TooFewConnections]]. */
  val tooFewConnections: MessageTemplate[ElasticsearchStartupError.TooFewConnections] =
    MessageTemplate[ElasticsearchStartupError.TooFewConnections](
      "The Elasticsearch cluster %s allows %s connections, fewer than the %s reads and writes it runs at the same time; raise connections.max-total or lower concurrency"
    )(_.cluster, _.maxTotal.toString, _.needed.toString)

  /** The message of [[dev.coilix.elasticsearch.ElasticsearchStartupError.MissingIndex]]. */
  val missingIndex: MessageTemplate[ElasticsearchStartupError.MissingIndex] =
    MessageTemplate[ElasticsearchStartupError.MissingIndex]("Entity type %s has no index behind the alias %s; run the installer")(
      _.entity,
      _.alias
    )

  /** The message of [[dev.coilix.elasticsearch.ElasticsearchStartupError.MissingFields]]. */
  val missingFields: MessageTemplate[ElasticsearchStartupError.MissingFields] =
    MessageTemplate[ElasticsearchStartupError.MissingFields](
      "The indexes of entity type %s behind the alias %s lack the fields %s; run the installer"
    )(_.entity, _.alias, _.fields.mkString(", "))

  /** The message of [[dev.coilix.elasticsearch.ElasticsearchStartupError.OutdatedFields]]. */
  val outdatedFields: MessageTemplate[ElasticsearchStartupError.OutdatedFields] =
    MessageTemplate[ElasticsearchStartupError.OutdatedFields](
      "The fields %s of the indexes of entity type %s behind the alias %s have outdated settings; run the installer"
    )(_.fields.mkString(", "), _.entity, _.alias)

  /** The message of [[dev.coilix.elasticsearch.ElasticsearchStartupError.ConflictingFields]]. */
  val conflictingFields: MessageTemplate[ElasticsearchStartupError.ConflictingFields] =
    MessageTemplate[ElasticsearchStartupError.ConflictingFields](
      "The indexes of entity type %s behind the alias %s have fields that only a reindex changes (found -> expected): %s"
    )(_.entity, _.alias, _.conflicts.map(_.describe).mkString(", "))

  /** The message of [[dev.coilix.elasticsearch.ElasticsearchStartupError.MissingSequenceIndex]]. */
  val missingSequenceIndex: MessageTemplate[ElasticsearchStartupError.MissingSequenceIndex] =
    MessageTemplate[ElasticsearchStartupError.MissingSequenceIndex](
      "The Elasticsearch cluster %s has no index %s for the counters of sequences; run the installer"
    )(_.cluster, _.index)
}
