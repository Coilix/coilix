package dev.coilix.cluster

import cats.data.EitherT
import cats.effect.IO
import cats.effect.std.Supervisor
import cats.syntax.all.*
import dev.coilix.annotation.Slf4s
import dev.coilix.common.EitherIO
import scala.concurrent.duration.FiniteDuration

/**
 * The [[dev.coilix.cluster.ClusterClient]] of the `cluster` bean: it writes requests with the codecs of their endpoint, sends
 * them through the transport, or to `local` for this replica, and turns the replies into values.
 *
 * @param cluster
 *   the members and the coordinator
 * @param transport
 *   carries requests to other replicas
 * @param local
 *   answers the requests to this replica
 * @param supervisor
 *   runs the calls of `tell`
 * @param requestTimeout
 *   the limit of calls that do not give one
 */
@Slf4s
case class DefaultClusterClient(
  cluster:        Cluster,
  transport:      ClusterTransport,
  local: ClusterRequest => IO[ClusterReply],
  supervisor:     Supervisor[IO],
  requestTimeout: FiniteDuration
) extends ClusterClient {

  override def ask[Req, Res](
    member:   Member,
    endpoint: ClusterEndpoint[Req, Res],
    request:  Req,
    timeout:  FiniteDuration
  ): EitherIO[ClusterError, Res] =
    EitherT(
      replyOf(member, endpoint, request)
        .map(responseOf(member, endpoint, _))
        .timeoutTo(timeout, IO.pure(Left(ClusterError.Timeout(member, timeout))))
    )

  override def broadcast[Req, Res](
    endpoint: ClusterEndpoint[Req, Res],
    request:  Req,
    timeout:  FiniteDuration
  ): IO[Map[Member, Either[ClusterError, Res]]] =
    cluster.members.flatMap(_.parTraverse(member => ask(member, endpoint, request, timeout).value.tupleLeft(member))).map(_.toMap)

  override def tell[Req](member: Member, endpoint: ClusterEndpoint[Req, Unit], request: Req): IO[Unit] =
    supervisor.supervise(ask(member, endpoint, request).leftSemiflatMap(error => logF.warn(error.message)).value).void

  override def askCoordinator[Req, Res](endpoint: ClusterEndpoint[Req, Res], request: Req): EitherIO[ClusterError, Res] =
    EitherT.liftF(cluster.coordinator).flatMap(ask(_, endpoint, request))

  private def replyOf[Req, Res](member: Member, endpoint: ClusterEndpoint[Req, Res], request: Req): IO[ClusterReply] =
    IO(ClusterRequest(endpoint.name, cluster.self, endpoint.requests.encode(request)))
      .flatMap(sent => if (member.index == cluster.self.index) local(sent) else transport.send(member, sent))
      .handleError(error => ClusterReply.Unreachable(s"${error.getClass.getSimpleName}: ${error.getMessage}"))

  private def responseOf[Req, Res](
    member:   Member,
    endpoint: ClusterEndpoint[Req, Res],
    reply:    ClusterReply
  ): Either[ClusterError, Res] =
    reply match {
      case ClusterReply.Answered(payload)      =>
        endpoint.responses.decode(payload).left.map(ClusterError.InvalidMessage(member, endpoint.name, _))
      case ClusterReply.NoHandler              => Left(ClusterError.NoHandler(member, endpoint.name))
      case ClusterReply.HandlerFailed(failure) => Left(ClusterError.HandlerFailed(member, endpoint.name, failure))
      case ClusterReply.InvalidRequest(reason) => Left(ClusterError.InvalidMessage(member, endpoint.name, reason))
      case ClusterReply.Unreachable(reason)    => Left(ClusterError.Unreachable(member, reason))
    }
}
