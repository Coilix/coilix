package dev.coilix.demo
package workshop

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/** What happened to a service job, the field `type` of its [[dev.coilix.demo.workshop.JobEvent]] in JSON. */
@Enumerated
enum JobEventKind {

  /** A part was ordered. */
  @EnumName("parts-ordered") case PartsOrdered

  /** Work stopped. */
  @EnumName(value = "paused", aliases = Array("on-hold")) case Paused

  /** Work goes on. */
  @EnumName("resumed") case Resumed
}
