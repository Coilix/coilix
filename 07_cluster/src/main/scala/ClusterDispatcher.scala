package dev.coilix.cluster

import cats.effect.IO

/** Answers the requests that reach this replica with the [[dev.coilix.cluster.ClusterHandler]] of their endpoint. */
private[cluster] case class ClusterDispatcher(handlers: Map[String, ClusterHandler[?, ?]]) {

  def dispatch(request: ClusterRequest): IO[ClusterReply] =
    handlers.get(request.endpoint).fold(IO.pure(ClusterReply.NoHandler))(answered(_, request))

  private def answered[Req, Res](handler: ClusterHandler[Req, Res], request: ClusterRequest): IO[ClusterReply] =
    handler.endpoint.requests
      .decode(request.payload)
      .fold(reason => IO.pure(ClusterReply.InvalidRequest(reason)), handled(handler, request.from, _))

  private def handled[Req, Res](handler: ClusterHandler[Req, Res], from: Member, decoded: Req): IO[ClusterReply] =
    handler
      .handle(decoded, from)
      .map(response => ClusterReply.Answered(handler.endpoint.responses.encode(response)))
      .handleError(error => ClusterReply.HandlerFailed(s"${error.getClass.getSimpleName}: ${error.getMessage}"))
}

private[cluster] object ClusterDispatcher {

  /** The dispatcher of `handlers`, or a failure when two of them serve the same endpoint. */
  def of(handlers: List[ClusterHandler[?, ?]]): IO[ClusterDispatcher] = {
    val duplicates = handlers.groupBy(_.endpoint.name).filter(_._2.size > 1)
    duplicates.headOption.fold(IO.pure(ClusterDispatcher(handlers.map(handler => handler.endpoint.name -> handler).toMap)))(
      (endpoint, clashing) =>
        IO.raiseError(DuplicateClusterHandlerException(endpoint, clashing.map(_.getClass.getName)))
    )
  }
}
