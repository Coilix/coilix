package dev.coilix.processing

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.common.EitherIO
import dev.coilix.config.ConfigurationException
import dev.coilix.context.BeanCreationException
import dev.coilix.context.NoSuchBeanException
import dev.coilix.diagnostics.HealthStatus
import dev.coilix.processing.Journal.awaitUntil
import dev.coilix.processing.fleet.Ticker
import dev.coilix.testkit.CoilixContextOps
import dev.coilix.testkit.CoilixIOTestSetup.*
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class DefaultProcessorManagerTest extends CatsEffectSuite with CoilixContextOps {

  private def fleet(journal: Journal): CoilixTestSetup =
    CoilixTestSetup.forPackages("dev.coilix.processing.fleet").addBean(journal)

  private def running(id: ProcessorId, manager: ProcessorManager): IO[Boolean] =
    awaited(manager.status(id).io.map(_.all(WorkerState.Running)))

  extension [A](operation: EitherIO[ProcessorError, A]) {
    private def io: IO[A] = ProcessorError.raised(operation)
  }

  private def awaited(condition: IO[Boolean]): IO[Boolean] =
    condition.ifM(IO.pure(true), IO.sleep(5.millis) *> awaited(condition)).timeoutTo(5.seconds, IO.pure(false))

  test("creates the processors with their dependencies without making them beans") {
    val journal = Journal()
    fleet(journal).withProperties("fleet.greeting" -> "hello").withIORuntime(munitIORuntime).useIO {
      awaitUntil(journal.contains("hello ticker#1")).map { greeted =>
        assertEquals(beanOption[Ticker], None)
        assertEquals(
          bean[ProcessorManager].processors.map(_.id),
          List(TestProcessor.Exporter, TestProcessor.Streamer, TestProcessor.Ticker)
        )
        assert(greeted, journal.all)
      }
    }
  }

  test("acquires, prepares and runs every shard of the replica on its own fiber") {
    val journal = Journal()
    fleet(journal).withIORuntime(munitIORuntime).useIO {
      running(TestProcessor.Ticker, bean[ProcessorManager]).map { started =>
        assert(started)
        assert(journal.all.indexOf("acquired ticker#0") < journal.all.indexOf("prepare ticker#0"), journal.all)
        assert(journal.contains("tick ticker#0"), journal.all)
      }
    }
  }

  test("stops a processor once, releases its shards and starts it again") {
    val journal = Journal()
    fleet(journal).withIORuntime(munitIORuntime).useIO {
      val manager = bean[ProcessorManager]
      for {
        _       <- running(TestProcessor.Ticker, manager)
        result  <- manager.stop(TestProcessor.Ticker).io
        _       <- manager.stop(TestProcessor.Ticker).io
        status  <- manager.status(TestProcessor.Ticker).io
        _       <- IO(assertEquals(journal.count("released ticker#0 Stopped"), 1))
        _       <- manager.start(TestProcessor.Ticker).io
        started <- awaitUntil(journal.count("acquired ticker#0") == 2)
      } yield {
        assertEquals(result, StopResult(TestProcessor.Ticker, List(0, 1), Nil))
        assert(status.all(WorkerState.Stopped))
        assert(started, journal.all)
      }
    }
  }

  test("releases every shard and closes the processors when the context closes") {
    val journal = Journal()
    fleet(journal).withIORuntime(munitIORuntime).useIO(running(TestProcessor.Streamer, bean[ProcessorManager])).map { started =>
      assert(started)
      assert(journal.contains("released ticker#1 Shutdown"), journal.all)
      assert(journal.contains("stream stopped streamer#0"), journal.all)
      assertEquals(journal.all.last, "closed ticker")
    }
  }

  test("completes a processor whose work ends") {
    val journal = Journal()
    fleet(journal).withIORuntime(munitIORuntime).useIO {
      for {
        completed <- awaited(bean[ProcessorManager].status(TestProcessor.Exporter).io.map(_.all(WorkerState.Completed)))
        released  <- awaitUntil(journal.contains("released exporter#0 Completed"))
      } yield {
        assert(completed)
        assertEquals(journal.startingWith("exported"), Vector("exported 256 slots of exporter#0"))
        assert(released, journal.all)
      }
    }
  }

  test("runs the shards that round-robin gives to this replica") {
    val journal = Journal()
    fleet(journal)
      .withProperties(
        "coilix.cluster.identity"         -> "static",
        "coilix.cluster.replicas"         -> "3",
        "coilix.cluster.replica-index"    -> "1",
        "coilix.processors.ticker.shards" -> "12"
      )
      .withIORuntime(munitIORuntime)
      .useIO {
        val manager = bean[ProcessorManager]
        val ticker  = manager.topology.processors.find(_.id == TestProcessor.Ticker).map(_.shards.map(_.shard))
        for {
          ticked <- awaitUntil(journal.contains("tick ticker#10"))
          result <- manager.restart(TestProcessor.Ticker, 0).value
        } yield {
          assertEquals(ticker, Some(List(1, 4, 7, 10)))
          assert(ticked, journal.all)
          assertEquals(result, Left(ProcessorError.ShardNotOwned(TestProcessor.Ticker, 0, List(0))))
        }
      }
  }

  test("restarts one shard without touching the others") {
    val journal = Journal()
    fleet(journal).withIORuntime(munitIORuntime).useIO {
      val manager = bean[ProcessorManager]
      for {
        _         <- running(TestProcessor.Ticker, manager)
        _         <- manager.restart(TestProcessor.Ticker, 1).io
        restarted <- awaitUntil(journal.count("prepare ticker#1") == 2)
      } yield {
        assert(restarted, journal.all)
        assertEquals((journal.count("prepare ticker#0"), journal.count("acquired ticker#1")), (1, 1))
      }
    }
  }

  test("restarts a failing shard with backoff and gives up after the allowed attempts") {
    val journal = Journal()
    CoilixTestSetup
      .forPackages("dev.coilix.processing.flaky")
      .addBean(journal)
      .withProperties(
        "coilix.processors.flaky.restart.backoff.initial" -> "5ms",
        "coilix.processors.flaky.restart.backoff.max"     -> "5ms",
        "coilix.processors.flaky.restart.max-attempts"    -> "2"
      )
      .withIORuntime(munitIORuntime)
      .useIO {
        val manager = bean[ProcessorManager]
        for {
          failed   <- awaited(manager.status(TestProcessor.Flaky).io.map(_.all(WorkerState.Failed)))
          shard    <- manager.status(TestProcessor.Flaky).io.map(_.shards.head)
          released <- awaitUntil(journal.contains("released flaky#0 Failed"))
          attempts  = journal.count("attempt flaky#0")
          _        <- manager.start(TestProcessor.Flaky).io
          again    <- awaitUntil(journal.count("attempt flaky#0") == 6)
        } yield {
          assert(failed, journal.all)
          assertEquals((attempts, shard.restarts, shard.counters.processed), (3, 2, 3L))
          assertEquals(
            shard.lastFailure.map(failure => (failure.stage, failure.message)),
            Some((FailureStage.Process, "the warehouse is offline"))
          )
          assert(released, journal.all)
          assert(again, journal.all)
        }
      }
  }

  test("pauses and resumes a processor, which degrades the health of the replica meanwhile") {
    val journal = Journal()
    fleet(journal).withIORuntime(munitIORuntime).useIO {
      val manager = bean[ProcessorManager]
      for {
        _       <- running(TestProcessor.Ticker, manager)
        _       <- manager.pause(TestProcessor.Ticker).io
        _       <- manager.pause(TestProcessor.Ticker, 1).io
        paused  <- manager.status(TestProcessor.Ticker).io
        health  <- manager.health
        ready   <- bean[ProcessingHealthIndicator].state
        _       <- manager.resume(TestProcessor.Ticker, 0).io
        partly  <- manager.status(TestProcessor.Ticker).io
        _       <- manager.resume(TestProcessor.Ticker).io
        resumed <- manager.health
        missing <- manager.pause(TestProcessor.Ticker, 7).value
      } yield {
        assert(paused.all(WorkerState.Paused), paused.toString)
        assertEquals(health.reasons, List("ticker#0 is Paused", "ticker#1 is Paused"))
        assertEquals(ready.status, HealthStatus.Degraded)
        assertEquals(partly.shards.map(_.state), List(WorkerState.Running, WorkerState.Paused))
        assertEquals(resumed, ProcessingHealth.up)
        assertEquals(missing, Left(ProcessorError.ShardNotOwned(TestProcessor.Ticker, 7, Nil)))
      }
    }
  }

  test("reports a failed shard as down in the health of the replica") {
    CoilixTestSetup.forPackages("dev.coilix.processing.halting").addBean(Journal()).withIORuntime(munitIORuntime).useIO {
      val manager = bean[ProcessorManager]
      awaited(manager.status(TestProcessor.Halting).io.map(_.all(WorkerState.Failed))) *> manager.health.map { health =>
        assertEquals(health.status, HealthStatus.Down)
        assertEquals(health.reasons, List("halting#0 is Failed: broken is broken"))
      }
    }
  }

  test("leaves processors idle without autostart and stopped when disabled") {
    fleet(Journal())
      .withProperties("coilix.processors.autostart" -> "false", "coilix.processors.exporter.enabled" -> "false")
      .withIORuntime(munitIORuntime)
      .useIO {
        val manager = bean[ProcessorManager]
        (manager.status(TestProcessor.Ticker).io, manager.status(TestProcessor.Exporter).io).mapN { (ticker, exporter) =>
          assert(ticker.all(WorkerState.Idle))
          assert(exporter.all(WorkerState.Stopped))
          assertEquals(manager.processors.find(_.id == TestProcessor.Exporter).map(_.settings.enabled), Some(false))
        }
      }
  }

  test("keeps a consistent state under operations from many fibers") {
    val journal = Journal()
    fleet(journal).withIORuntime(munitIORuntime).useIO {
      val manager = bean[ProcessorManager]
      for {
        _      <- List.range(0, 100).parTraverse_ { index =>
                    if (index % 2 == 0) manager.start(TestProcessor.Ticker).io else manager.restart(TestProcessor.Ticker).io
                  }
        _      <- manager.stop(TestProcessor.Ticker).io
        status <- manager.status(TestProcessor.Ticker).io
      } yield {
        assert(status.all(WorkerState.Stopped))
        assertEquals(journal.count("acquired ticker#0"), journal.count("released ticker#0 Stopped"))
      }
    }
  }

  test("rejects an identifier without a processor") {
    fleet(Journal()).withIORuntime(munitIORuntime).useIO {
      bean[ProcessorManager].start(TestProcessor.Twin).value.map(result =>
        assertEquals(result, Left(ProcessorError.NoSuchProcessor(TestProcessor.Twin)))
      )
    }
  }

  test("fails at startup when two processors have the same identifier") {
    startupFailure[InvalidProcessorException](CoilixTestSetup.forPackages("dev.coilix.processing.duplicate")).map { error =>
      assert(
        messages(error).exists(_.contains("FirstTwin and dev.coilix.processing.duplicate.SecondTwin have the same identifier twin"))
      )
    }
  }

  test("fails at startup when no engine runs a processor") {
    startupFailure[InvalidProcessorException](CoilixTestSetup.forPackages("dev.coilix.processing.orphan")).map { error =>
      assert(messages(error).exists(_.contains("Processor orphan (dev.coilix.processing.orphan.Orphan) has no engine")))
    }
  }

  test("fails at startup when a processor has more shards than slots") {
    startupFailure[ConfigurationException](fleet(Journal()).withProperties("coilix.processors.ticker.shards" -> "300")).map {
      error =>
        assert(messages(error).exists(_.contains("Processor ticker has 300 shards but only 256 slots")))
    }
  }

  test("restarts on a failed element and sends it to dead letters on its second delivery") {
    val journal = Journal()
    CoilixTestSetup
      .forPackages("dev.coilix.processing.poison")
      .addBean(journal)
      .withProperties(
        "coilix.processors.booking.restart.backoff.initial" -> "5ms",
        "coilix.processors.booking.restart.backoff.max"     -> "5ms"
      )
      .withIORuntime(munitIORuntime)
      .useIO {
        val manager = bean[ProcessorManager]
        for {
          completed <- awaited(manager.status(TestProcessor.Booking).io.map(_.all(WorkerState.Completed)))
          shard     <- manager.status(TestProcessor.Booking).io.map(_.shards.head)
          letters   <- bean[DeadLetterBrowser].list(TestProcessor.Booking, 10)
        } yield {
          assert(completed, journal.all)
          assertEquals(
            journal.all,
            Vector("book good 1", "book bad 1", "book good 1", "book bad 2", "book late 1")
          )
          assertEquals((shard.restarts, shard.counters.deadLettered), (1, 1L))
          assertEquals(letters.map(letter => (letter.elementId, letter.deliveries)), List(("bad", 2)))
        }
      }
  }

  test("takes the failure handling of the configuration instead of the code") {
    val journal = Journal()
    CoilixTestSetup
      .forPackages("dev.coilix.processing.poison")
      .addBean(journal)
      .withProperties("coilix.processors.booking.failures.otherwise.name" -> "dead-letter")
      .withIORuntime(munitIORuntime)
      .useIO {
        val manager = bean[ProcessorManager]
        for {
          completed <- awaited(manager.status(TestProcessor.Booking).io.map(_.all(WorkerState.Completed)))
          shard     <- manager.status(TestProcessor.Booking).io.map(_.shards.head)
        } yield {
          assert(completed, journal.all)
          assertEquals(journal.all, Vector("book good 1", "book bad 1", "book late 1"))
          assertEquals((shard.restarts, shard.counters.deadLettered), (0, 1L))
        }
      }
  }

  test("fails at startup when the configured failure handling names an unknown decision") {
    val setup = CoilixTestSetup
      .forPackages("dev.coilix.processing.poison")
      .addBean(Journal())
      .withProperties(
        "coilix.processors.booking.failures.otherwise.name"       -> "retry",
        "coilix.processors.booking.failures.poison.after"         -> "2",
        "coilix.processors.booking.failures.poison.decision.name" -> "panic"
      )
    startupFailure[BeanCreationException](setup).map { error =>
      assert(messages(error).exists(_.contains("Unknown dev.coilix.processing.FailureDecisionKind 'panic'")), messages(error))
    }
  }

  test("fails at startup when an error class lists a type that is not an exception") {
    val setup = CoilixTestSetup
      .forPackages("dev.coilix.processing.poison")
      .addBean(Journal())
      .withProfiles("wrong-error-classes")
    startupFailure[BeanCreationException](setup).map { error =>
      assert(Option(error.getCause).exists(_.isInstanceOf[ConfigurationException]), messages(error))
      assert(messages(error).exists(_.contains("java.lang.String is not an exception class")), messages(error))
    }
  }

  test("stops a shard as failed without a restart on the decision Stop") {
    val journal = Journal()
    CoilixTestSetup.forPackages("dev.coilix.processing.halting").addBean(journal).withIORuntime(munitIORuntime).useIO {
      val manager = bean[ProcessorManager]
      for {
        failed <- awaited(manager.status(TestProcessor.Halting).io.map(_.all(WorkerState.Failed)))
        shard  <- manager.status(TestProcessor.Halting).io.map(_.shards.head)
      } yield {
        assert(failed, journal.all)
        assertEquals((journal.count("attempt broken"), shard.restarts), (1, 0))
        assertEquals(shard.lastFailure.map(_.message), Some("broken is broken"))
      }
    }
  }

  test("fails at startup when a processor has a concurrency below one") {
    startupFailure[InvalidProcessorException](CoilixTestSetup.forPackages("dev.coilix.processing.crowded")).map { error =>
      assert(
        messages(
          error
        ).exists(_.contains("Processor crowded (dev.coilix.processing.crowded.Crowded) is invalid: has concurrency 0")),
        messages(error)
      )
    }
  }

  test("fails at startup when failure handling drops elements after processing") {
    startupFailure[InvalidProcessorException](CoilixTestSetup.forPackages("dev.coilix.processing.reckless")).map { error =>
      assert(
        messages(
          error
        ).exists(_.contains("Processor reckless (dev.coilix.processing.reckless.Reckless) has invalid failure handling")),
        messages(error)
      )
    }
  }

  test("fails at startup when a bean injects a processor") {
    startupFailure[NoSuchBeanException](CoilixTestSetup.forPackages("dev.coilix.processing.misuse")).map { error =>
      assert(messages(error).exists(_.contains("Processor")), messages(error))
    }
  }

  private def startupFailure[E <: Throwable](setup: CoilixTestSetup)(using scala.reflect.ClassTag[E]): IO[E] =
    setup.withIORuntime(munitIORuntime).useIO(IO.unit).intercept[E]

  private def messages(error: Throwable): List[String] =
    List.unfold(Option(error))(_.map(current => (String.valueOf(current.getMessage), Option(current.getCause))))

  test("publishes the state changes and the failures of shards as processor events in their order") {
    val journal = Journal()
    CoilixTestSetup
      .forPackages("dev.coilix.processing.flaky")
      .addBean(journal)
      .withProperties(
        "coilix.processors.flaky.restart.backoff.initial" -> "5ms",
        "coilix.processors.flaky.restart.backoff.max"     -> "5ms",
        "coilix.processors.flaky.restart.max-attempts"    -> "1"
      )
      .withIORuntime(munitIORuntime)
      .useIO {
        for {
          published <- awaited(IO(recordedEvents[ProcessorEvent.ShardStateChanged].exists(_.to == WorkerState.Failed)))
          failures   = recordedEvents[ProcessorEvent.ShardFailed]
          states     = recordedEvents[ProcessorEvent.ShardStateChanged].map(change => (change.from, change.to))
        } yield {
          assert(published, states.toString)
          assertEquals(
            failures.map(failure => (failure.processor, failure.shard, failure.failure.message)).distinct,
            List((TestProcessor.Flaky, 0, "the warehouse is offline"))
          )
          assertEquals(failures.size, 2)
          assertEquals(
            states,
            List(
              WorkerState.Idle      -> WorkerState.Preparing,
              WorkerState.Preparing -> WorkerState.Running,
              WorkerState.Running   -> WorkerState.Backoff,
              WorkerState.Backoff   -> WorkerState.Preparing,
              WorkerState.Preparing -> WorkerState.Running,
              WorkerState.Running   -> WorkerState.Failed
            )
          )
        }
      }
  }
}
