package dev.coilix.cluster

import cats.effect.IO
import dev.coilix.annotation.Bean
import dev.coilix.annotation.ConditionalOnMissingBean
import dev.coilix.annotation.Configuration
import dev.coilix.annotation.Slf4s
import dev.coilix.common.ResourceIO
import dev.coilix.config.Environment
import java.time.Clock

/** The beans of the cluster module: `clusterSettings`, `replicaIdentity`, `clusterTransport` and `cluster`. */
@Slf4s
@Configuration
final class ClusterConfiguration {

  /** The settings under `coilix.cluster`, or the defaults in a context without an environment. */
  @Bean
  def clusterSettings(environment: Option[Environment]): ClusterSettings =
    environment.fold(ClusterSettings())(ClusterSettings.from)

  /**
   * The identity of this replica, resolved from the settings and the environment variables.
   *
   * @throws dev.coilix.cluster.ReplicaIdentityException
   *   if the identity cannot be resolved, which stops the startup
   */
  @Bean
  def replicaIdentity(settings: ClusterSettings): ReplicaIdentity = {
    val identity = ReplicaIdentityResolver(sys.env, Clock.systemUTC).resolve(settings)
    log.info(s"Running as replica ${identity.self.index} of ${identity.replicaCount} (${identity.self.id})")
    identity
  }

  /**
   * The transport of `coilix.cluster.transport`: none, or the [[dev.coilix.cluster.InMemoryClusterNetwork]] bean, or a network
   * of its own when the context has none. A module that brings another transport registers its own bean of the type.
   */
  @Bean
  @ConditionalOnMissingBean(Array(classOf[ClusterTransport]))
  def clusterTransport(settings: ClusterSettings, network: Option[InMemoryClusterNetwork]): IO[ClusterTransport] =
    settings.transport match {
      case TransportMode.Disabled => IO.pure(NoClusterTransport)
      case TransportMode.InMemory => network.fold(InMemoryClusterNetwork.create)(IO.pure)
    }

  /** The replicas this replica reaches and the client that calls them. */
  @Bean
  def cluster(identity: ReplicaIdentity, transport: ClusterTransport, settings: ClusterSettings): ResourceIO[DefaultCluster] =
    DefaultCluster.resource(identity, transport, settings)
}
