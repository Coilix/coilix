package dev.coilix.elasticsearch

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/** When a write becomes visible to searches. */
@Enumerated(ignoreCase = true)
enum RefreshPolicy(val parameter: Option[String]) {

  /** At the next periodic refresh of the index, the fastest. */
  @EnumName("none") case None extends RefreshPolicy(Option.empty)

  /** Before the write answers, waiting for the next refresh; what tests and reads after writes need. */
  @EnumName("wait-for") case WaitFor extends RefreshPolicy(Some("wait_for"))

  /** At once, refreshing the shards of the write; costly under load. */
  @EnumName("immediate") case Immediate extends RefreshPolicy(Some("true"))
}
