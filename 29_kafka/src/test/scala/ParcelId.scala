package dev.coilix.kafka

import dev.coilix.common.id.Identifier
import dev.coilix.common.id.TimeOrderedIdType
import dev.coilix.common.id.TypeCode

case class ParcelId(value: String) extends AnyVal with Identifier

object ParcelId extends TimeOrderedIdType[ParcelId](TypeCode(1)) {

  given TopicCodec[ParcelId] = TopicCodec[String].imap(ParcelId(_))(_.value)
}
