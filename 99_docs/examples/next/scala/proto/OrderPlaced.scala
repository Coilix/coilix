package com.example
package proto

import dev.coilix.common.proto.ProtoCodec
import dev.coilix.common.proto.ProtoNumber
import dev.coilix.kafka.TopicCodec
import java.time.Instant
import java.util.UUID

final case class OrderPlaced(
  @ProtoNumber(1) id:       UUID,
  @ProtoNumber(2) customer: String,
  @ProtoNumber(3) lines:    List[OrderLine],
  @ProtoNumber(4) priority: Priority,
  @ProtoNumber(5) placedAt: Instant,
  @ProtoNumber(6) coupon:   Option[String]
) derives ProtoCodec

object OrderPlaced {
  given TopicCodec[OrderPlaced] = TopicCodec.proto
}
