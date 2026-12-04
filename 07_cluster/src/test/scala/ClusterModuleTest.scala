package dev.coilix.cluster

import cats.effect.IO
import dev.coilix.context.CoilixModules
import munit.CatsEffectSuite

final class ClusterModuleTest extends CatsEffectSuite {

  test("is found on the classpath") {
    assert(CoilixModules.entries.exists(_.key == "cluster"))
  }

  test("a context without settings runs as the only replica without a transport") {
    Replicas.context("", Nil).use { context =>
      IO {
        assertEquals(context.getBean[ReplicaIdentity].replicaCount, 1)
        assertEquals(context.getBean[ClusterTransport], NoClusterTransport)
      }
    }
  }

  test("the identity and the transport come from the configuration") {
    Replicas.context("coilix.cluster { identity = static, replicas = 5, replica-index = 4, transport = in-memory }", Nil).use {
      context =>
        context.getBean[Cluster].members.map { members =>
          val identity = context.getBean[ReplicaIdentity]
          assertEquals((identity.self.index, identity.replicaCount), (4, 5))
          assertEquals(members.map(_.index), List(4))
          assert(context.getBean[ClusterTransport].isInstanceOf[InMemoryClusterNetwork])
        }
    }
  }
}
