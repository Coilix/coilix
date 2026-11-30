package dev.coilix.processing

import cats.effect.IO
import cats.effect.Ref
import fs2.Stream
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class ConcurrencyTest extends CatsEffectSuite {

  private def ran(concurrency: Concurrency[String], elements: List[String])(
    took: String => Int
  ): IO[(List[String], Int, List[String])] =
    for {
      running  <- Ref.of[IO, Int](0)
      maximum  <- Ref.of[IO, Int](0)
      finished <- Ref.of[IO, List[String]](Nil)
      emitted  <- Stream
                    .emits(elements)
                    .through(concurrency.through[String, String](identity)(element =>
                      worked(element, took(element), running, maximum, finished)
                    ))
                    .compile
                    .toList
      most     <- maximum.get
      order    <- finished.get
    } yield (emitted, most, order.reverse)

  private def worked(
    element:  String,
    millis:   Int,
    running:  Ref[IO, Int],
    maximum:  Ref[IO, Int],
    finished: Ref[IO, List[String]]
  ): IO[String] =
    running.updateAndGet(_ + 1).flatMap(now => maximum.update(_.max(now))) *> IO.sleep(millis.millis) *>
      running.update(_ - 1) *> finished.update(element :: _).as(element)

  test("processes one element at a time by default") {
    ran(Concurrency.sequential, List("a", "b", "c"))(_ => 5).map { (emitted, most, order) =>
      assertEquals((emitted, most, order), (List("a", "b", "c"), 1, List("a", "b", "c")))
    }
  }

  test("processes elements in parallel up to the limit and emits them in the order of the source") {
    ran(Concurrency.parallel(2), List("slow", "fast", "next"))(element => if (element == "slow") 100 else 5).map {
      (emitted, most, order) =>
        assertEquals(emitted, List("slow", "fast", "next"))
        assertEquals(most, 2)
        assertEquals(order.head, "fast")
    }
  }

  test("processes elements with the same key one after another and other keys in parallel") {
    val elements = List("a1", "b1", "a2", "b2")
    ran(Concurrency.perKey[String](4)(_.take(1)), elements)(element => if (element == "a1") 60 else 5).map {
      (emitted, most, order) =>
        assertEquals(emitted, elements)
        assert(order.indexOf("a1") < order.indexOf("a2"), order)
        assert(order.indexOf("b1") < order.indexOf("a1"), order)
        assert(most >= 2, most.toString)
    }
  }

  test("reports a limit below one") {
    assertEquals(Concurrency.parallel(0).problem, Some("has concurrency 0, at least 1 is needed"))
    assertEquals(Concurrency.perKey[String](-1)(identity).problem, Some("has concurrency -1, at least 1 is needed"))
    assertEquals(Concurrency.sequential.problem, None)
  }
}
