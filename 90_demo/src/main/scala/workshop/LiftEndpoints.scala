package dev.coilix.demo
package workshop

import dev.coilix.cluster.ClusterEndpoint

/** The operations that the workshops, the replicas of the demo, offer each other. */
object LiftEndpoints {

  /** The number of free lifts of a workshop. */
  val FreeLifts: ClusterEndpoint[Unit, Int] = ClusterEndpoint("workshop.free-lifts")
}
