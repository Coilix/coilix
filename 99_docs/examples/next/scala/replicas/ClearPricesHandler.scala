package com.example
package replicas

import cats.effect.IO
import dev.coilix.annotation.Component
import dev.coilix.cluster.ClusterEndpoint
import dev.coilix.cluster.ClusterHandler
import dev.coilix.cluster.Member

@Component
class ClearPricesHandler(cache: PriceCache) extends ClusterHandler[ClearPrices, Int] {
  override def endpoint: ClusterEndpoint[ClearPrices, Int] = PriceEndpoints.Clear

  override def handle(request: ClearPrices, from: Member): IO[Int] = IO(cache.clear(request.sku))
}
