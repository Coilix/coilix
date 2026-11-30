package dev.coilix.processing

import cats.effect.IO

/**
 * The states of the keys of one shard of a [[dev.coilix.processing.StatefulProcessor]].
 *
 * A store is opened for every start of the shard's worker with [[dev.coilix.processing.StatefulProcessor.store]] and holds
 * only the keys of the slots of the shard, so a store that keeps its states apart by slot moves whole slots when shards
 * change. [[dev.coilix.processing.InMemoryStateStore]] keeps the states in memory; a store backed by a compacted topic or a
 * database implements the same operations. A failed operation goes through the failure handling as the stage `State`.
 *
 * @tparam K
 *   the type of the keys
 * @tparam S
 *   the type of the states
 */
trait StateStore[K, S] {

  /** The state of the key, if it has one. */
  def get(key: K): IO[Option[S]]

  /** Stores the state of the key. */
  def put(key: K, state: S): IO[Unit]

  /** Removes the state of the key. */
  def remove(key: K): IO[Unit]

  /** Every stored state of the shard, for ticks and retention. */
  def entries: IO[List[StoredState[K, S]]]
}
