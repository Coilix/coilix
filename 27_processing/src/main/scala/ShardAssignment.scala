package dev.coilix.processing

/**
 * Decides which shards of a processor run on which replica of the application.
 *
 * The assignment is chosen per processor with `coilix.processors.<name>.assignment`, or for every processor with
 * `coilix.processors.defaults.assignment`. When a processor has fewer shards than the application has replicas, some
 * replicas run none of its shards.
 */
trait ShardAssignment {

  /** The name of the assignment in the configuration, such as `round-robin`. */
  def name: String

  /** The replicas, by index, that run the shard. */
  def replicasOf(shard: Int, shardCount: Int, replicaCount: Int): List[Int]

  /** The shards, in ascending order, that run on the replica with the given index. */
  def shardsOf(replica: Int, shardCount: Int, replicaCount: Int): List[Int] =
    Range(0, shardCount).filter(replicasOf(_, shardCount, replicaCount).contains(replica)).toList
}

/** The assignments that need no coordination between replicas. */
object ShardAssignment {

  /** Shard `i` runs on replica `i % replicaCount`. The default. */
  val roundRobin: ShardAssignment = RoundRobinAssignment()

  /** Each replica runs a contiguous range of shards. */
  val range: ShardAssignment = RangeAssignment()

  /** Every shard runs on every replica, for sources that split the work between replicas themselves. */
  val all: ShardAssignment = AllReplicasAssignment()

  /** Every shard runs on one replica. With one shard, the processor runs once in the whole application. */
  def pinned(replica: Int): ShardAssignment = PinnedAssignment(replica)

  /** The assignment of `kind`, pinned to `pinnedReplica` for [[dev.coilix.processing.ShardAssignmentKind.Pinned]]. */
  def of(kind: ShardAssignmentKind, pinnedReplica: Int): ShardAssignment =
    kind match {
      case ShardAssignmentKind.RoundRobin => roundRobin
      case ShardAssignmentKind.Range      => range
      case ShardAssignmentKind.All        => all
      case ShardAssignmentKind.Pinned     => pinned(pinnedReplica)
    }
}
