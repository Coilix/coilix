package com.example
package replicas

import dev.coilix.annotation.Component
import dev.coilix.cluster.ReplicaIdentity

@Component
final class InvoiceBatches(identity: ReplicaIdentity) {
  def mine(shops: List[Int]): List[Int] =
    shops.filter(shop => shop % identity.replicaCount == identity.self.index)
}
