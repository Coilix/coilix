package dev.coilix.cluster

import dev.coilix.config.Environment
import scala.concurrent.duration.DurationInt
import scala.concurrent.duration.FiniteDuration

/**
 * Settings of the cluster module, read from `coilix.cluster`. Every key is optional.
 *
 * ```yaml
 * coilix.cluster:
 *   identity: stateful-set
 *   replicas: 3
 *   transport: in-memory
 *   request-timeout: 2s
 * ```
 *
 * @param identity
 *   how the replica finds out its number
 * @param replicas
 *   the number of replicas, required by the `static` and `stateful-set` modes
 * @param replicaIndex
 *   the number of this replica, required by the `static` mode
 * @param replicaId
 *   the name of this replica, by default the `HOSTNAME` variable, which is the pod name in Kubernetes
 * @param version
 *   the version of the application, shown to other replicas
 * @param transport
 *   how the replica reaches the others, by default not at all
 * @param requestTimeout
 *   how long a call to another replica waits for its response unless the call gives a limit
 */
final case class ClusterSettings(
  identity:       IdentityMode   = IdentityMode.Single,
  replicas:       Option[Int]    = None,
  replicaIndex:   Option[Int]    = None,
  replicaId:      Option[String] = None,
  version:        String         = "unknown",
  transport:      TransportMode  = TransportMode.Disabled,
  requestTimeout: FiniteDuration = 5.seconds
)

/** Reading of [[dev.coilix.cluster.ClusterSettings]] from the configuration. */
object ClusterSettings {

  /** The configuration path of the settings. */
  val path: String = "coilix.cluster"

  /**
   * The settings under `coilix.cluster`, with defaults for missing keys.
   *
   * @throws dev.coilix.config.ConfigurationException
   *   if a value cannot be read, such as an unknown identity mode
   */
  def from(environment: Environment): ClusterSettings =
    ClusterSettings(
      identity       = environment.get[IdentityMode](s"$path.identity").getOrElse(IdentityMode.Single),
      replicas       = environment.get[Int](s"$path.replicas"),
      replicaIndex   = environment.get[Int](s"$path.replica-index"),
      replicaId      = environment.get[String](s"$path.replica-id"),
      version        = environment.get[String](s"$path.version").getOrElse("unknown"),
      transport      = environment.get[TransportMode](s"$path.transport").getOrElse(TransportMode.Disabled),
      requestTimeout = environment.get[FiniteDuration](s"$path.request-timeout").getOrElse(5.seconds)
    )
}
