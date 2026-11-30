package dev.coilix.cluster

import cats.data.EitherT
import cats.effect.IO
import scala.concurrent.duration.FiniteDuration

/**
 * Calls the [[dev.coilix.cluster.ClusterHandler]]s of other replicas, and of this one, through
 * [[dev.coilix.cluster.ClusterEndpoint]]s. A call to this replica runs its handler directly, without the transport.
 *
 * ```scala
 * @Component
 * final class UserLogout(cluster: Cluster) {
 *   def onLogout(user: UUID): IO[Map[Member, Either[ClusterError, Unit]]] =
 *     cluster.client.broadcast(CacheEndpoints.Invalidate, InvalidateCache(user, "logout"))
 * }
 * ```
 *
 * Calls without a limit wait at most `coilix.cluster.request-timeout`. A call that gives no response ends with a
 * [[dev.coilix.cluster.ClusterError]] instead of a failure, because in a cluster a partial failure is normal.
 */
trait ClusterClient {

  /** The limit of calls that do not give one, from `coilix.cluster.request-timeout`. */
  def requestTimeout: FiniteDuration

  /** The response of `member` to `request`, waiting at most `timeout`. */
  def ask[Req, Res](
    member:   Member,
    endpoint: ClusterEndpoint[Req, Res],
    request:  Req,
    timeout:  FiniteDuration
  ): EitherT[IO, ClusterError, Res]

  /** The response of `member` to `request`, waiting at most the request timeout. */
  final def ask[Req, Res](member: Member, endpoint: ClusterEndpoint[Req, Res], request: Req): EitherT[IO, ClusterError, Res] =
    ask(member, endpoint, request, requestTimeout)

  /** The response of every replica, this one included, to `request`, asked at the same time, each within `timeout`. */
  def broadcast[Req, Res](
    endpoint: ClusterEndpoint[Req, Res],
    request:  Req,
    timeout:  FiniteDuration
  ): IO[Map[Member, Either[ClusterError, Res]]]

  /** The response of every replica, this one included, to `request`, each within the request timeout. */
  final def broadcast[Req, Res](endpoint: ClusterEndpoint[Req, Res], request: Req): IO[Map[Member, Either[ClusterError, Res]]] =
    broadcast(endpoint, request, requestTimeout)

  /** Sends `request` to `member` without waiting for it; a call that gives no response is logged. */
  def tell[Req](member: Member, endpoint: ClusterEndpoint[Req, Unit], request: Req): IO[Unit]

  /** The response of the coordinator of the cluster to `request`, waiting at most the request timeout. */
  def askCoordinator[Req, Res](endpoint: ClusterEndpoint[Req, Res], request: Req): EitherT[IO, ClusterError, Res]
}
