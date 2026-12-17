package dev.coilix.elasticsearch

import cats.effect.IO
import cats.effect.Resource
import cats.syntax.all.*
import dev.coilix.common.CoilixException
import dev.coilix.common.ResourceIO

/**
 * Every Elasticsearch client of the application by its name, one per cluster from `coilix.elasticsearch.clusters`. The
 * client of the cluster `default` is also a bean of its own, so most code takes [[dev.coilix.elasticsearch.ElasticsearchClient]]
 * directly; code that works with other clusters picks them here.
 *
 * @param clients
 *   the clients by their names
 */
case class ElasticsearchClients(clients: Map[String, ElasticsearchClient]) {

  /** The client of the cluster `name`; throws [[dev.coilix.elasticsearch.NoSuchElasticsearchClusterException]] when it is not configured. */
  def client(name: String): ElasticsearchClient =
    find(name).getOrElse(throw NoSuchElasticsearchClusterException(name, names))

  /** The client of the cluster `name`, or `None` when it is not configured. */
  def find(name: String): Option[ElasticsearchClient] = clients.get(name)

  /** The names of the clusters in alphabetical order. */
  def names: List[String] = clients.keys.toList.sorted
}

/** Opening of the clients of the settings. */
object ElasticsearchClients {

  /** The name of the cluster that entity types and sequences use unless they name another one. */
  val Default: String = "default"

  /**
   * A client for each cluster of the settings, opened in alphabetical order and closed in the reverse order; fails with all
   * [[dev.coilix.elasticsearch.ElasticsearchSettings.errors]] before opening any.
   */
  def resource(settings: ElasticsearchSettings, metrics: ElasticsearchMetrics): ResourceIO[ElasticsearchClients] =
    Resource.eval(checked(settings)) *> opened(settings, metrics)

  private def checked(settings: ElasticsearchSettings): IO[Unit] =
    IO.raiseWhen(settings.errors.nonEmpty)(
      CoilixException(settings.errors.map(_.text.toString).mkString("Elasticsearch clusters cannot be opened:\n", "\n", ""))
    )

  private def opened(settings: ElasticsearchSettings, metrics: ElasticsearchMetrics): ResourceIO[ElasticsearchClients] =
    settings.clusters.toList
      .sortBy(_._1)
      .traverse((name, cluster) => ElasticsearchClient.resource(name, cluster, metrics).tupleLeft(name))
      .map(clients => ElasticsearchClients(clients.toMap))
}
