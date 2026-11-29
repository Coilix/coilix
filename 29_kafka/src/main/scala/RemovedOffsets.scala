package dev.coilix.kafka

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/**
 * What a consumer group does with a committed offset that the retention of the topic already removed, which happens when the
 * group did not read a partition for longer than the retention. Set by `removed-offsets` in the consumer settings of a client.
 */
@Enumerated(ignoreCase = true)
enum RemovedOffsets {

  /** Moves the offset to the oldest record still kept before the group reads, so only the removed records are lost. */
  @EnumName("oldest") case MoveToOldest

  /** Leaves the offset to `offset-reset`, which with `latest` skips the records still kept and with `none` fails. */
  @EnumName("reset") case FollowReset
}
