package dev.coilix.elasticsearch

import dev.coilix.common.proto.ProtoCodec
import dev.coilix.common.proto.ProtoNumber

/**
 * The documents that a replica wrote, which every replica removes from its cache.
 *
 * @param entity
 *   the name of the entity type
 * @param ids
 *   the identifiers of the documents
 */
case class EvictDocuments(@ProtoNumber(1) entity: String, @ProtoNumber(2) ids: List[String]) derives ProtoCodec
