package dev.coilix.kafka

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/** How many replicas confirm a record before the producer counts it as sent (`acks`). */
@Enumerated(ignoreCase = true)
enum Acks(val kafkaName: String) {

  /** All replicas in sync, so a confirmed record survives the loss of the leader. */
  @EnumName("all") case All extends Acks("all")

  /** Only the leader, so a record can be lost when the leader fails before the replicas copy it. */
  @EnumName(value = "leader", aliases = Array("1")) case Leader extends Acks("1")

  /** None: the producer does not wait, and a record can be lost without an error. */
  @EnumName(value = "none", aliases = Array("0")) case Unconfirmed extends Acks("0")
}
