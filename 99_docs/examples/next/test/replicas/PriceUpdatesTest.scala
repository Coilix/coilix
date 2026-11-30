package com.example
package replicas

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.cluster.InMemoryClusterNetwork
import dev.coilix.testkit.CoilixIOTestSetup.*
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite

final class PriceUpdatesTest extends CatsEffectSuite {

  private def replica(network: InMemoryClusterNetwork, index: Int) =
    CoilixTestSetup
      .forApplication[ReplicasApplication.type]
      .withProperties(
        "coilix.cluster.identity"      -> "static",
        "coilix.cluster.replicas"      -> "2",
        "coilix.cluster.replica-index" -> index.toString,
        "coilix.cluster.transport"     -> "in-memory"
      )
      .addBean(network)
      .withIORuntime(munitIORuntime)
      .resource

  test("a changed price clears the caches of both replicas") {
    InMemoryClusterNetwork.create.flatMap { network =>
      (replica(network, 0), replica(network, 1)).tupled.use { (first, second) =>
        first.getBean[PriceUpdates].changed("tea").map { answers =>
          assertEquals(answers.map((member, answer) => member.index -> answer), Map(0 -> Right(1), 1 -> Right(1)))
          assertEquals((first.getBean[PriceCache].skus, second.getBean[PriceCache].skus), (Set("coffee"), Set("coffee")))
        }
      }
    }
  }
}
