package dev.coilix.elasticsearch.testkit

import cats.effect.IO
import cats.effect.Resource
import cats.syntax.all.*
import dev.coilix.common.ResourceIO
import dev.coilix.elasticsearch.ElasticsearchClients
import dev.coilix.elasticsearch.ElasticsearchClusterSettings
import dev.coilix.elasticsearch.ElasticsearchMetrics
import dev.coilix.elasticsearch.ElasticsearchSettings
import dev.coilix.elasticsearch.EntityIndexes
import dev.coilix.elasticsearch.IndexInstaller
import dev.coilix.elasticsearch.RefreshPolicy
import dev.coilix.elasticsearch.RequestLabels
import dev.coilix.elasticsearch.RestRequest
import dev.coilix.entity.EntityType
import dev.coilix.entity.Sequence
import java.util.UUID

/**
 * The indexes of one test on the node of the test JVM, under a prefix that no other test uses.
 *
 * @param uri
 *   the address of the node
 * @param prefix
 *   the beginning of the names of the indexes of the test
 * @param clients
 *   the clients of the clusters of the test, all on the same node
 */
case class ElasticsearchTestRun(uri: String, prefix: String, clients: ElasticsearchClients) {

  /**
   * The properties that lead an application to the node and the prefix of the test, whose writes are visible to searches
   * when they return.
   */
  def properties: List[(String, String)] =
    clients.names.flatMap { name =>
      val path = s"${ElasticsearchSettings.path}.clusters.$name"
      List(s"$path.uris.0" -> uri, s"$path.prefix" -> prefix, s"$path.refresh" -> "immediate")
    }

  /** Creates the indexes of `types` and the counters of `sequences`, and fails with all their problems when there is any. */
  def install(types: List[EntityType[?, ?]], sequences: List[Sequence]): IO[EntityIndexes] = {
    val indexes =
      EntityIndexes(IndexInstaller(clients), ElasticsearchSettings(installOnStart = true), types, sequences)
    indexes.prepare.as(indexes)
  }

  private def removed: IO[Unit] =
    List(s"/$prefix-*", s"/_index_template/$prefix-*").traverse_ { path =>
      clients.client(ElasticsearchClients.Default).write(RequestLabels.raw("cleanup"))(RestRequest("DELETE", path))
    }
}

/** Creates the runs of tests. */
object ElasticsearchTestRun {

  /**
   * A run under a new prefix on the node, started when it does not run yet, with a client for `default` and each of
   * `clusters`; its indexes and templates are removed afterwards.
   */
  def resource(clusters: List[String]): ResourceIO[ElasticsearchTestRun] =
    for {
      uri     <- Resource.eval(ElasticsearchTestNode.uri)
      prefix  <- Resource.eval(newPrefix)
      metrics <- Resource.eval(ElasticsearchMetrics.none)
      clients <- ElasticsearchClients.resource(settingsOf(uri, prefix, clusters), metrics)
      run     <- Resource.make(IO.pure(ElasticsearchTestRun(uri, prefix, clients)))(_.removed)
    } yield run

  private def settingsOf(uri: String, prefix: String, clusters: List[String]): ElasticsearchSettings = {
    val cluster = ElasticsearchClusterSettings(List(uri), prefix = prefix, refresh = RefreshPolicy.Immediate)
    ElasticsearchSettings((ElasticsearchClients.Default :: clusters).map(_ -> cluster).toMap)
  }

  private def newPrefix: IO[String] =
    IO(UUID.randomUUID()).map(id => s"t${id.toString.replace("-", "").take(12)}")
}
