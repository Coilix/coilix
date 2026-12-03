package dev.coilix.processing

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/** What follows when the work of a shard ends by itself, `on-completion` in the configuration of a processor. */
@Enumerated(ignoreCase = true)
enum CompletionAction {

  /** The shard becomes `Completed`; the default. */
  @EnumName("stop") case Stop

  /** The shard starts again after `completion-delay`. */
  @EnumName("restart") case Restart
}
