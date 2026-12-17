package dev.coilix.elasticsearch

import cats.effect.IO
import cats.effect.Ref
import com.sksamuel.elastic4s.ElasticRequest
import com.sksamuel.elastic4s.HttpClient
import com.sksamuel.elastic4s.HttpResponse

/** Sends each request to the next of the nodes of a cluster in turn. */
case class RoundRobinHttpClient(nodes: Vector[HttpClient[IO]], next: Ref[IO, Int]) extends HttpClient[IO] {
  require(nodes.nonEmpty, "A cluster needs at least one node")

  override def send(request: ElasticRequest): IO[HttpResponse] =
    next.getAndUpdate(index => (index + 1) % nodes.size).flatMap(index => nodes(index).send(request))

  override def close(): IO[Unit] = IO.unit
}

/** Clients over several nodes. */
object RoundRobinHttpClient {

  /** A client over `nodes`, starting at the first. */
  def of(nodes: Vector[HttpClient[IO]]): IO[RoundRobinHttpClient] =
    Ref.of[IO, Int](0).map(RoundRobinHttpClient(nodes, _))
}
