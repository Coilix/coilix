package dev.coilix.processing

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/** The [[dev.coilix.processing.ShardAssignment]] chosen by `assignment` in the configuration of a processor. */
@Enumerated(ignoreCase = true)
enum ShardAssignmentKind {

  /** [[dev.coilix.processing.ShardAssignment.roundRobin]], the default. */
  @EnumName("round-robin") case RoundRobin

  /** [[dev.coilix.processing.ShardAssignment.range]]. */
  @EnumName("range") case Range

  /** [[dev.coilix.processing.ShardAssignment.all]]. */
  @EnumName("all") case All

  /** [[dev.coilix.processing.ShardAssignment.pinned]] to the replica of `pinned-replica`. */
  @EnumName("pinned") case Pinned
}
