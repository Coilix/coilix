package dev.coilix.cluster
package cache

import dev.coilix.common.proto.ProtoCodec
import dev.coilix.common.proto.ProtoNumber
import java.util.UUID

final case class InvalidateCache(@ProtoNumber(1) user: UUID, @ProtoNumber(2) reason: String) derives ProtoCodec
