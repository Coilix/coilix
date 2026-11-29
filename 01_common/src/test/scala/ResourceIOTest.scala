package dev.coilix.common

import cats.effect.IO
import cats.effect.Ref
import munit.CatsEffectSuite

final class ResourceIOTest extends CatsEffectSuite {

  private case class Turnstile(journal: Ref[IO, List[String]], failStart: Boolean = false) extends ServiceLifecycle {

    override def start: IO[Unit] =
      journal.update(_ :+ "started") *> IO.raiseWhen(failStart)(IllegalStateException("jammed"))

    override def stop: IO[Unit] = journal.update(_ :+ "stopped")
  }

  test("starts the service when acquired and stops it when released") {
    for {
      journal <- IO.ref(List.empty[String])
      _       <- ResourceIO.lifecycle(Turnstile(journal)).use(_ => journal.update(_ :+ "used"))
      entries <- journal.get
    } yield assertEquals(entries, List("started", "used", "stopped"))
  }

  test("starts the service that an IO makes") {
    for {
      journal <- IO.ref(List.empty[String])
      _       <- ResourceIO.lifecycleEval(IO(Turnstile(journal))).use_
      entries <- journal.get
    } yield assertEquals(entries, List("started", "stopped"))
  }

  test("does not stop a service whose start failed") {
    for {
      journal <- IO.ref(List.empty[String])
      failure <- ResourceIO.lifecycle(Turnstile(journal, failStart = true)).use_.attempt
      entries <- journal.get
    } yield assertEquals((failure.left.map(_.getMessage), entries), (Left("jammed"), List("started")))
  }

  test("keeps the defaults of start and stop doing nothing") {
    ResourceIO.lifecycle(new ServiceLifecycle {}).use_.assertEquals(())
  }
}
