package com.example
package replicas

import dev.coilix.cluster.ClusterCodec

final case class ClearPrices(sku: String) derives ClusterCodec
