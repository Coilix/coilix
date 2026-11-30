package dev.coilix.processing

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.cluster.Member
import java.time.Instant
import munit.CatsEffectSuite

final class InMemoryStateStoreTest extends CatsEffectSuite {

  private val replica = Member(0, "replica-0", None, Instant.EPOCH, "test")

  private def shard(index: Int, shardCount: Int, slotCount: Int = 8): IO[Shard] =
    Shard.create(TestProcessor.Ticker, SlotSet(index, shardCount, slotCount), replica)

  test("keeps the states of a shard by slot, so each shard sees only the keys of its slots") {
    val keys = (1 to 20).map(number => s"car-$number").toList
    for {
      store   <- InMemoryStateStore.create[String, Int]
      whole   <- shard(0, 1).flatMap(store.opened)
      _       <- keys.traverse_(key => whole.put(key, key.length))
      first   <- shard(0, 2).flatMap(store.opened).flatMap(_.entries)
      second  <- shard(1, 2).flatMap(store.opened).flatMap(_.entries)
      removed <- whole.remove("car-1") *> whole.get("car-1")
    } yield {
      assertEquals((first ++ second).map(_.key).sorted, keys.sorted)
      assert(first.forall(entry => ShardKeys.slotOf(entry.key, 8) % 2 == 0), first.toString)
      assertEquals(removed, None)
    }
  }

  test("refuses a shard with another number of slots") {
    for {
      store <- InMemoryStateStore.create[String, Int]
      _     <- shard(0, 1, 8).flatMap(store.opened)
      error <- shard(0, 1, 16).flatMap(store.opened).attempt
    } yield assert(error.left.exists(_.getMessage.contains("have 8 slots, but the shard ticker#0 has 16")), error.toString)
  }
}
