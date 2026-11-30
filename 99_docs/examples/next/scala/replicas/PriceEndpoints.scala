package com.example
package replicas

import dev.coilix.cluster.ClusterEndpoint

object PriceEndpoints {
  val Clear: ClusterEndpoint[ClearPrices, Int] = ClusterEndpoint("prices.clear")
}
