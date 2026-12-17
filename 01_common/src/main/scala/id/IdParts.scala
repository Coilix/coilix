package dev.coilix.common
package id

import java.time.Instant

/**
 * What an identifier says about itself, read by [[dev.coilix.common.id.IdCodec.decode]].
 *
 * @param createdAt
 *   the time of creation, to the millisecond, of a time-ordered identifier; `None` for a deterministic one
 */
case class IdParts(kind: IdKind, typeCode: TypeCode, bucket: Bucket, createdAt: Option[Instant])
