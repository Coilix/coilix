package dev.coilix.cluster

import cats.effect.IO
import dev.coilix.common.ResourceIO

/**
 * Carries requests between replicas. The `cluster` module has `none`, which reaches no other replica, and `in-memory`, which
 * connects contexts in one JVM for tests; a module may bring another one, such as HTTP, as a bean of this type.
 */
trait ClusterTransport {

  /** The replicas this transport currently reaches, this one included once it serves. */
  def members: IO[List[Member]]

  /** Delivers `request` to `target` and waits for its reply; a request it cannot deliver gives `Unreachable`. */
  def send(target: Member, request: ClusterRequest): IO[ClusterReply]

  /** Makes `self` reachable, answering with `receiver`, until the resource is released. */
  def serve(self: Member, receiver: ClusterRequest => IO[ClusterReply]): ResourceIO[Unit]
}
