package dev.coilix.processing

import cats.effect.IO
import cats.effect.Ref

/**
 * The [[dev.coilix.processing.StateStore]] of one shard over the slots of an [[dev.coilix.processing.InMemoryStateStore]].
 *
 * @param slots
 *   the states of every slot of the processor
 * @param shardSlots
 *   the slots of the shard
 */
case class InMemoryShardStates[K, S](slots: Ref[IO, Map[Int, Map[K, StoredState[K, S]]]], shardSlots: SlotSet)
    extends StateStore[K, S] {

  override def get(key: K): IO[Option[S]] = slots.get.map(_.get(slotOf(key)).flatMap(_.get(key)).map(_.state))

  override def put(key: K, state: S): IO[Unit] =
    IO.realTimeInstant.flatMap(now => updated(key)(_.updated(key, StoredState(key, state, now))))

  override def remove(key: K): IO[Unit] = updated(key)(_ - key)

  override def entries: IO[List[StoredState[K, S]]] =
    slots.get.map(all => shardSlots.toList.flatMap(slot => all.get(slot).toList.flatMap(_.values)))

  private def updated(key: K)(change: Map[K, StoredState[K, S]] => Map[K, StoredState[K, S]]): IO[Unit] = {
    val slot = slotOf(key)
    slots.update(all => all.updated(slot, change(all.getOrElse(slot, Map.empty))))
  }

  private def slotOf(key: K): Int = ShardKeys.slotOf(key.toString, shardSlots.slotCount)
}
