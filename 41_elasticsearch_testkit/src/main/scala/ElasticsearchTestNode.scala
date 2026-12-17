package dev.coilix.elasticsearch.testkit

import cats.effect.IO
import org.testcontainers.elasticsearch.ElasticsearchContainer
import org.testcontainers.utility.DockerImageName

/**
 * One Elasticsearch node in a container for the whole test JVM, without security, started by the first test that needs it
 * and removed by Testcontainers when the JVM ends. It needs Docker.
 *
 * The node creates an index on a write only for a partition by time, so a write of an entity type whose index was not
 * installed fails instead of making an index with guessed fields.
 */
object ElasticsearchTestNode {

  /** The system property with another image, such as one with an analysis plugin or from a mirror. */
  val ImageProperty: String = "coilix.test.elasticsearch-image"

  /** The image of the node unless [[dev.coilix.elasticsearch.testkit.ElasticsearchTestNode.ImageProperty]] is set. */
  val DefaultImage: String = "docker.elastic.co/elasticsearch/elasticsearch:9.6.0"

  /** The address of the running node, such as `http://localhost:32768`; the first use starts it, which takes some seconds. */
  def uri: IO[String] = IO.blocking(started)

  private lazy val started: String = {
    val container = containerOf(sys.props.getOrElse(ImageProperty, DefaultImage))
    container.start()
    s"http://${container.getHttpHostAddress}"
  }

  private def containerOf(image: String): ElasticsearchContainer =
    ElasticsearchContainer(
      DockerImageName.parse(image).asCompatibleSubstituteFor("docker.elastic.co/elasticsearch/elasticsearch")
    )
      .withEnv("xpack.security.enabled", "false")
      .withEnv("action.destructive_requires_name", "false")
      .withEnv("action.auto_create_index", "+*-20*,-*")
      .withEnv("cluster.routing.allocation.disk.threshold_enabled", "false")
      .withEnv("ES_JAVA_OPTS", "-Xms512m -Xmx512m")
}
