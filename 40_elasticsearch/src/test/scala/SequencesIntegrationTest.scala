package dev.coilix.elasticsearch

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.elasticsearch.shipping.LabelNumbers
import dev.coilix.elasticsearch.shipping.ParcelNumbers
import dev.coilix.entity.SequenceScope
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class SequencesIntegrationTest extends CatsEffectSuite {

  override def munitIOTimeout: scala.concurrent.duration.Duration = 3.minutes

  private given SequenceScope = SequenceScope.tenant("north")

  private def replica(run: ElasticsearchNode.Run): IO[ElasticsearchSequences] =
    SequenceBlocks.create.map(ElasticsearchSequences(run.clients, _, ReplicaBroadcast(None)))

  private def withSequences[A](use: (ElasticsearchNode.Run, ElasticsearchSequences) => IO[A]): IO[A] =
    ElasticsearchNode.run(Nil).use { run =>
      SequenceIndex(run.clients).install(ParcelNumbers).value *> replica(run).flatMap(use(run, _))
    }

  test("checking reports a cluster without the index, and installing creates it once") {
    ElasticsearchNode.run(Nil).use { run =>
      val index = SequenceIndex(run.clients)
      for {
        before    <- index.check(ParcelNumbers).value
        installed <- List.fill(3)(index.install(ParcelNumbers).value).parSequence
        after     <- index.check(ParcelNumbers).value
      } yield {
        assertEquals(before, Left(ElasticsearchStartupError.MissingSequenceIndex("default", s"${run.prefix}-sequences")))
        assertEquals((installed, after), (List.fill(3)(Right(())), Right(())))
      }
    }
  }

  List(ParcelNumbers, LabelNumbers).foreach { sequence =>
    test(s"gives unique numbers to replicas that ask at the same time, with blocks of ${sequence.blockSize}") {
      withSequences { (run, first) =>
        for {
          second  <- replica(run)
          third   <- replica(run)
          numbers <- List(first, second, third).flatMap(List.fill(40)(_)).parTraverse(_.next(sequence))
        } yield {
          assertEquals(numbers.distinct.size, 120)
          assert(numbers.min == 1L && numbers.max < 121L + 3 * sequence.blockSize, numbers.sorted.toString)
        }
      }
    }
  }

  test("counts for each tenant from 1, also one with special characters, and shows the last number given out") {
    withSequences { (_, sequences) =>
      val odd = SequenceScope.tenant("north/side 1+ż?#%")
      for {
        unused <- sequences.current(ParcelNumbers)
        north  <- sequences.nextBatch(ParcelNumbers, 5)
        other  <- sequences.next(ParcelNumbers)(using odd)
        last   <- sequences.current(ParcelNumbers)
        shown  <- sequences.current(ParcelNumbers)(using odd)
      } yield assertEquals((unused, north.toList, other, last, shown), (None, List(1L, 2L, 3L, 4L, 5L), 1L, Some(5L), Some(1L)))
    }
  }

  test("goes on after the value it was reset to, beyond the numbers of an Int, without the rest of the block") {
    withSequences { (_, sequences) =>
      for {
        _     <- sequences.next(LabelNumbers)
        _     <- sequences.reset(LabelNumbers, Int.MaxValue.toLong)
        next  <- sequences.next(LabelNumbers)
        block <- sequences.nextBatch(LabelNumbers, 15)
      } yield {
        assertEquals(next, Int.MaxValue + 1L)
        assertEquals(block.toList, List.tabulate(15)(offset => Int.MaxValue + 2L + offset))
      }
    }
  }
}
