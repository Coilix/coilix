package dev.coilix.processing

import cats.effect.IO
import cats.effect.Ref
import dev.coilix.common.CoilixException

/**
 * The states of every slot of a processor in memory, kept across restarts of its workers until the application stops; the
 * default store of a [[dev.coilix.processing.StatefulProcessor]].
 *
 * [[dev.coilix.processing.InMemoryStateStore.opened]] gives the [[dev.coilix.processing.StateStore]] of one shard, whose keys
 * go to slots by [[dev.coilix.processing.ShardKeys.slotOfKey]]: an identifier by its bucket, another key by its text, so the
 * text of such a key must be stable. The store remembers the number of slots it was first opened with and refuses a shard
 * with another number, because its keys would belong to other slots.
 *
 * @param slots
 *   the states by slot and key
 * @param slotCount
 *   the number of slots, once the store was opened
 */
case class InMemoryStateStore[K, S](slots: Ref[IO, Map[Int, Map[K, StoredState[K, S]]]], slotCount: Ref[IO, Option[Int]]) {

  /**
   * The store of the slots of `shard`.
   *
   * @throws dev.coilix.common.CoilixException
   *   in the effect, if the store was opened with another number of slots
   */
  def opened(shard: Shard): IO[StateStore[K, S]] =
    slotCount
      .modify(known => (known.orElse(Some(shard.slots.slotCount)), known))
      .flatMap(known => known.filter(_ != shard.slots.slotCount).fold(IO.pure(storeOf(shard)))(changed(shard, _)))

  private def storeOf(shard: Shard): StateStore[K, S] = InMemoryShardStates(slots, shard.slots)

  private def changed(shard: Shard, known: Int): IO[StateStore[K, S]] =
    IO.raiseError(
      CoilixException(
        List(
          s"The states of ${shard.processor.name} have $known slots, but the shard $shard has ${shard.slots.slotCount};",
          "changing the number of slots needs a migration of the states"
        ).mkString(" ")
      )
    )
}

/** Creating in-memory stores. */
object InMemoryStateStore {

  /** An empty store, created outside of an effect so that a processor can hold it from its construction. */
  def unsafe[K, S](): InMemoryStateStore[K, S] =
    InMemoryStateStore(Ref.unsafe[IO, Map[Int, Map[K, StoredState[K, S]]]](Map.empty), Ref.unsafe[IO, Option[Int]](None))

  /** An empty store. */
  def create[K, S]: IO[InMemoryStateStore[K, S]] = IO(unsafe[K, S]())
}
