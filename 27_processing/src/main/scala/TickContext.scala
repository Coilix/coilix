package dev.coilix.processing

/**
 * What a tick of a [[dev.coilix.processing.StatefulProcessor]] knows about the state it visits.
 *
 * @param shard
 *   the shard of the state
 * @param key
 *   the key of the state
 */
case class TickContext[+K](shard: Shard, key: K)
