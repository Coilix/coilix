package dev.coilix.cluster

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/** The transport of the replicas, set by `coilix.cluster.transport`; a module may replace it with a bean of its own. */
@Enumerated(ignoreCase = true)
enum TransportMode {

  /** The replica talks to no other replica. This is the default. */
  @EnumName("none") case Disabled

  /** Contexts in one JVM that share an [[dev.coilix.cluster.InMemoryClusterNetwork]] bean reach each other, for tests. */
  @EnumName("in-memory") case InMemory
}
