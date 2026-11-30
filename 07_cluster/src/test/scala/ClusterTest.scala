package dev.coilix.cluster

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.cluster.cache.CacheEndpoints
import dev.coilix.cluster.cache.InvalidateCache
import dev.coilix.cluster.cache.TokenCache
import dev.coilix.cluster.clash.FirstPing
import dev.coilix.cluster.clash.SecondPing
import dev.coilix.context.ConfigurableApplicationContext
import java.util.UUID
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class ClusterTest extends CatsEffectSuite {

  private val user = UUID.fromString("7f1c1a52-58c4-4bb5-9b0e-4a33f0c9d2a1")

  private def clusterOf(context: ConfigurableApplicationContext): Cluster = context.getBean[Cluster]

  private def threeReplicas[A](test: List[ConfigurableApplicationContext] => IO[A]): IO[A] =
    InMemoryClusterNetwork.create.flatMap(network => (0 until 3).toList.traverse(Replicas.replica(network, _, 3)).use(test))

  test("every replica sees the three members and replica 0 as the coordinator") {
    threeReplicas { replicas =>
      replicas.traverse(context => (clusterOf(context).members, clusterOf(context).coordinator).tupled).map { views =>
        assertEquals(views.map(_._1.map(_.index)).distinct, List(List(0, 1, 2)))
        assertEquals(views.map(_._2.index).distinct, List(0))
      }
    }
  }

  test("asks another replica, whose handler sees the asking replica") {
    threeReplicas { replicas =>
      val asking = clusterOf(replicas(1))
      asking.client.ask(clusterOf(replicas(2)).self, CacheEndpoints.Invalidate, InvalidateCache(user, "logout")).value.map {
        response =>
          assertEquals(response, Right(1))
          assertEquals(replicas(2).getBean[TokenCache].all, List((user, "invalidated", 1)))
          assertEquals(replicas(1).getBean[TokenCache].all, Nil)
      }
    }
  }

  test("broadcasts to every replica, itself included, and gets each answer") {
    threeReplicas { replicas =>
      clusterOf(replicas(0)).client.broadcast(CacheEndpoints.Invalidate, InvalidateCache(user, "password changed")).map { answers =>
        assertEquals(answers.map((member, answer) => member.index -> answer), Map(0 -> Right(1), 1 -> Right(1), 2 -> Right(1)))
        assertEquals(replicas.map(_.getBean[TokenCache].all.map(_._3)), List(List(0), List(0), List(0)))
      }
    }
  }

  test("tells a replica without waiting for its handler") {
    threeReplicas { replicas =>
      for {
        coordinator <- clusterOf(replicas(2)).coordinator
        _           <- clusterOf(replicas(2)).client.tell(coordinator, CacheEndpoints.Forget, user)
        forgotten   <- awaited(IO(replicas(0).getBean[TokenCache].all.nonEmpty))
      } yield {
        assert(forgotten)
        assertEquals(replicas(0).getBean[TokenCache].all, List((user, "forgotten", 2)))
      }
    }
  }

  test("asks the coordinator") {
    threeReplicas { replicas =>
      clusterOf(replicas(2)).client.askCoordinator(CacheEndpoints.Invalidate, InvalidateCache(user, "audit")).value.map { answer =>
        assertEquals(answer, Right(1))
        assertEquals(replicas(0).getBean[TokenCache].all.map(_._3), List(2))
      }
    }
  }

  test("returns the failures of a call as values") {
    threeReplicas { replicas =>
      val client = clusterOf(replicas(0)).client
      val other  = clusterOf(replicas(1)).self
      for {
        slow    <- client.ask(other, CacheEndpoints.Slow, "wait", 50.millis).value
        broken  <- client.ask(other, CacheEndpoints.Broken, "print").value
        unknown <- client.ask(other, CacheEndpoints.Unknown, "hello").value
      } yield {
        assertEquals(slow, Left(ClusterError.Timeout(other, 50.millis)))
        assertEquals(broken, Left(ClusterError.HandlerFailed(other, "cache.broken", "IllegalStateException: cannot print")))
        assertEquals(unknown, Left(ClusterError.NoHandler(other, "cache.unknown")))
      }
    }
  }

  test("a replica that has closed is unreachable and the next one becomes the coordinator") {
    InMemoryClusterNetwork.create.flatMap { network =>
      Replicas.replica(network, 1, 2).use { second =>
        for {
          first    <- Replicas.replica(network, 0, 2).use(context => IO.pure(clusterOf(context).self))
          members  <- clusterOf(second).members
          leader   <- clusterOf(second).coordinator
          response <- clusterOf(second).client.ask(first, CacheEndpoints.Invalidate, InvalidateCache(user, "gone")).value
        } yield {
          assertEquals((members.map(_.index), leader.index), (List(1), 1))
          assertEquals(response, Left(ClusterError.Unreachable(first, "replica 0 does not serve")))
        }
      }
    }
  }

  test("two handlers of one endpoint stop the startup") {
    InMemoryClusterNetwork.create.flatMap { network =>
      Replicas.replica(network, 0, 1, List(classOf[FirstPing], classOf[SecondPing])).use_.attempt.map { started =>
        val failure = started.fold(identity, _ => fail("the startup did not fail"))
        assert(failure.isInstanceOf[DuplicateClusterHandlerException], failure.toString)
        assert(failure.getMessage.startsWith("The cluster endpoint ping has several handlers"), failure.getMessage)
      }
    }
  }

  test("without a transport the replica is the whole cluster and still answers itself") {
    Replicas.context("coilix.cluster { identity = static, replicas = 2, replica-index = 1 }", Replicas.cacheBeans).use { context =>
      val cluster = clusterOf(context)
      val other   = cluster.self.copy(index = 0, id = "replica-0")
      for {
        members <- cluster.members
        self    <- cluster.client.ask(cluster.self, CacheEndpoints.Invalidate, InvalidateCache(user, "local")).value
        remote  <- cluster.client.ask(other, CacheEndpoints.Invalidate, InvalidateCache(user, "remote")).value
      } yield {
        assertEquals((members, self), (List(cluster.self), Right(1)))
        assert(remote.left.exists(_.isInstanceOf[ClusterError.Unreachable]), remote.toString)
      }
    }
  }

  private def awaited(condition: IO[Boolean]): IO[Boolean] =
    condition.ifM(IO.pure(true), IO.sleep(5.millis) *> awaited(condition)).timeoutTo(5.seconds, IO.pure(false))
}
