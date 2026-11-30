package dev.coilix.processing

import java.time.Instant

/**
 * The state of one key in a [[dev.coilix.processing.StateStore]].
 *
 * @param key
 *   the key
 * @param state
 *   the state
 * @param updatedAt
 *   when the state was last stored, from which ticks count how long the key has been idle
 */
case class StoredState[+K, +S](key: K, state: S, updatedAt: Instant)
