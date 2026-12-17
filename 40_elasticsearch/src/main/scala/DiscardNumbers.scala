package dev.coilix.elasticsearch

import dev.coilix.common.proto.ProtoCodec
import dev.coilix.common.proto.ProtoNumber

/**
 * A counter that a replica reset, whose numbers taken in advance every replica drops.
 *
 * @param counter
 *   the key of the counter
 */
case class DiscardNumbers(@ProtoNumber(1) counter: String) derives ProtoCodec
