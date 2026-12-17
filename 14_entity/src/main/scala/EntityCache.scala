package dev.coilix.entity

import scala.concurrent.duration.FiniteDuration

/**
 * The cache of documents of an entity type read by identifier, kept by every replica and cleared on all of them when a
 * document is written.
 *
 * @param maxSize
 *   the most documents kept
 * @param ttl
 *   how long a document is kept after it was read, a limit for a change whose clearing did not reach a replica
 */
case class EntityCache(maxSize: Int, ttl: FiniteDuration)
