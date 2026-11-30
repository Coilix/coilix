package dev.coilix.demo
package workshop

import dev.coilix.common.proto.ProtoCodec
import dev.coilix.common.proto.ProtoNumber
import dev.coilix.kafka.TopicCodec
import java.time.Instant

/**
 * The value of a check-in on Kafka, a protobuf message, so the owner app and other services read it in any language.
 *
 * @param desk
 *   the desk that checked the vehicle in
 * @param at
 *   when the vehicle was checked in
 */
final case class CheckInAnnouncement(@ProtoNumber(1) desk: String, @ProtoNumber(2) at: Instant) derives ProtoCodec

/** The codec of [[dev.coilix.demo.workshop.CheckInAnnouncement]] on Kafka. */
object CheckInAnnouncement {

  /** The protobuf message as the value of a record. */
  given TopicCodec[CheckInAnnouncement] = TopicCodec.proto
}
