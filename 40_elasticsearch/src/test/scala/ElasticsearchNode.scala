package dev.coilix.elasticsearch

import cats.effect.IO
import cats.effect.Resource
import cats.syntax.all.*
import dev.coilix.entity.AccessHierarchy
import dev.coilix.entity.EntityActor
import dev.coilix.entity.EntityChangeListener
import dev.coilix.entity.EntityType
import dev.coilix.metrics.Metrics
import java.util.UUID
import org.testcontainers.elasticsearch.ElasticsearchContainer
import org.testcontainers.utility.DockerImageName

/**
 * One Elasticsearch node in a container for the whole test JVM, started on first use and removed by Testcontainers when the
 * JVM ends. Each test works under a prefix of its own, so its indexes never meet those of another test, and removes them.
 */
object ElasticsearchNode {

  private val image: String =
    sys.props.getOrElse("coilix.test.elasticsearch-image", "docker.elastic.co/elasticsearch/elasticsearch:9.6.0")

  /** The address of the node, such as `http://localhost:32768`. */
  lazy val uri: String = {
    val container = ElasticsearchContainer(
      DockerImageName.parse(image).asCompatibleSubstituteFor("docker.elastic.co/elasticsearch/elasticsearch")
    )
      .withEnv("xpack.security.enabled", "false")
      .withEnv("action.destructive_requires_name", "false")
      .withEnv("cluster.routing.allocation.disk.threshold_enabled", "false")
      .withEnv("ES_JAVA_OPTS", "-Xms512m -Xmx512m")
    container.start()
    s"http://${container.getHttpHostAddress}"
  }

  /** What a test works with: the client and the repository of its prefix. */
  case class Run(prefix: String, clients: ElasticsearchClients, repository: ElasticsearchEntityRepository) {

    /** The client of the cluster `default`. */
    def client: ElasticsearchClient = clients.client(ElasticsearchClients.Default)

    /** The installer of the indexes of the prefix. */
    def installer: IndexInstaller = IndexInstaller(clients)

    /** Sends a request and gives the successful response. */
    def send(request: RestRequest): IO[RestResponse] =
      client.write(RequestLabels.raw("test"))(request).flatMap(client.successful(request))
  }

  /** The settings of the cluster `default` of a test under `prefix`, whose writes are visible to searches at once. */
  def settingsOf(prefix: String): ElasticsearchClusterSettings =
    ElasticsearchClusterSettings(List(uri), prefix = prefix, refresh = RefreshPolicy.WaitFor)

  /**
   * A run under a new prefix with the indexes of `types` installed, whose indexes and templates are removed afterwards.
   *
   * @param settings
   *   changes the settings of the cluster of the run
   */
  def run(
    types:     List[EntityType[?, ?]],
    listeners: List[EntityChangeListener]                                   = Nil,
    settings:  ElasticsearchClusterSettings => ElasticsearchClusterSettings = identity
  ): Resource[IO, Run] = {
    val prefix = s"t${UUID.randomUUID().toString.replace("-", "").take(12)}"
    for {
      metrics <- Resource.eval(ElasticsearchMetrics(Metrics.noop))
      clients <- ElasticsearchClients.resource(
                   ElasticsearchSettings(Map(ElasticsearchClients.Default -> settings(settingsOf(prefix)))),
                   metrics
                 )
      run      =
        Run(prefix, clients, ElasticsearchEntityRepository(clients, AccessHierarchy.flat, EntityActor.fixed("tester"), listeners))
      _       <- Resource.make(IO.unit)(_ => removed(run))
      _       <- Resource.eval(types.traverse_(installed(run, _)))
    } yield run
  }

  private def installed(run: Run, entityType: EntityType[?, ?]): IO[Unit] =
    run.installer.install(entityType).value.flatMap {
      case Left(error) => IO.raiseError(RuntimeException(error.text.toString))
      case Right(_)    => IO.unit
    }

  private def removed(run: Run): IO[Unit] =
    run.client.write(RequestLabels.raw("cleanup"))(RestRequest("DELETE", s"/${run.prefix}-*")) *>
      run.client.write(RequestLabels.raw("cleanup"))(RestRequest("DELETE", s"/_index_template/${run.prefix}-*")).void
}
