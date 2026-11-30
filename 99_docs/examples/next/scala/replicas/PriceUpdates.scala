package com.example
package replicas

import cats.effect.IO
import dev.coilix.annotation.Component
import dev.coilix.cluster.Cluster
import dev.coilix.cluster.ClusterError
import dev.coilix.cluster.Member

@Component
class PriceUpdates(cluster: Cluster) {
  def changed(sku: String): IO[Map[Member, Either[ClusterError, Int]]] =
    cluster.client.broadcast(PriceEndpoints.Clear, ClearPrices(sku))
}
