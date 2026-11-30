package dev.coilix.demo

import cats.effect.IO
import cats.effect.unsafe.IORuntime
import cats.syntax.all.*
import dev.coilix.cluster.Cluster
import dev.coilix.cluster.InMemoryClusterNetwork
import dev.coilix.common.ResourceIO
import dev.coilix.concurrency.AsyncTasks
import dev.coilix.context.ConfigurableApplicationContext
import dev.coilix.context.ProxiedBean
import dev.coilix.demo.vehicle.Vin
import dev.coilix.demo.workshop.BayMaintenance
import dev.coilix.demo.workshop.BookingDesk
import dev.coilix.demo.workshop.CheckInLog
import dev.coilix.demo.workshop.ClaimRejectedException
import dev.coilix.demo.workshop.DiagnosticStation
import dev.coilix.demo.workshop.FaultCodeExport
import dev.coilix.demo.workshop.FaultLedger
import dev.coilix.demo.workshop.FaultSummary
import dev.coilix.demo.workshop.FaultSummaryBoard
import dev.coilix.demo.workshop.FileJobArchive
import dev.coilix.demo.workshop.FleetRegistry
import dev.coilix.demo.workshop.JobArchive
import dev.coilix.demo.workshop.LiftBoard
import dev.coilix.demo.workshop.LiftNetwork
import dev.coilix.demo.workshop.ModuleCensus
import dev.coilix.demo.workshop.PortalSession
import dev.coilix.demo.workshop.ProcessorWatch
import dev.coilix.demo.workshop.RecallBoard
import dev.coilix.demo.workshop.RecallBriefing
import dev.coilix.demo.workshop.RecallCheck
import dev.coilix.demo.workshop.ServiceBoardGate
import dev.coilix.demo.workshop.ServiceDesk
import dev.coilix.demo.workshop.ServiceJobs
import dev.coilix.demo.workshop.TroubleshootingDesk
import dev.coilix.demo.workshop.WarrantyClaim
import dev.coilix.demo.workshop.WarrantyDesk
import dev.coilix.demo.workshop.WorkshopProcessor
import dev.coilix.diagnostics.Health
import dev.coilix.diagnostics.HealthStatus
import dev.coilix.logging.LogLevel
import dev.coilix.logging.LogLevels
import dev.coilix.processing.ErrorClass
import dev.coilix.processing.ErrorClassifier
import dev.coilix.processing.FailureDecision
import dev.coilix.processing.PoisonRule
import dev.coilix.processing.ProcessorError
import dev.coilix.processing.ProcessorManager
import dev.coilix.processing.ProcessorStatus
import dev.coilix.processing.WorkerState
import dev.coilix.security.AccessDecision
import dev.coilix.security.Principal
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixIOTestSetup.*
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class DemoIOTest extends CatsEffectSuite with CoilixIOSuite {
  private given CoilixTestSetup = CoilixTestSetup.forApplication[DemoApplication.type]

  coilixTest("the morning briefing reads the pinned recall notice, written as an IO test") {
    bean[RecallBriefing].run(arguments).map(_ =>
      assertEquals((bean[RecallBriefing].isDone, bean[RecallBoard].pinned.isDefined), (true, true))
    )
  }

  coilixTest("checks recalls of the whole fleet with IO, waiting for the portal on the blocking executor") {
    bean[RecallCheck].openRecalls.map(lines =>
      assertEquals(
        (lines.map(_.takeWhile(_ != ':')), lines.forall(_.contains("coilix-blocking-"))),
        (List("WVWZZZ1KZ6W000001", "TMBJJ7NE8J0000002"), true)
      )
    )
  }

  test("logs in to the portal with a Resource bean, downloads the bulletin with an IO bean and logs out when closing") {
    summon[CoilixTestSetup].resource.use(portalCheck).map(result =>
      assertEquals(
        (result._1.isOpen, result._2.forall(_.contains("in bulletin 2026-11")), result._1.url),
        (false, true, "https://oem-portal.example.com/workshop-keys")
      )
    )
  }

  coilixTest(
    "pauses bookings while every lift is taken, told by the lifts health indicator and HealthChanged",
    summon[CoilixTestSetup].withSynchronousEvents
  ) {
    val lifts  = bean[LiftBoard]
    val health = bean[Health]
    for {
      _         <- IO((lifts.occupy(), lifts.occupy())) *> health.refresh()
      readiness <- health.readiness
      liveness  <- health.liveness
      full       = (readiness, liveness, bean[BookingDesk].accepting)
      _         <- IO(lifts.release()) *> health.refresh()
      freed     <- health.readiness
    } yield assertEquals(
      (full, freed, bean[BookingDesk].accepting),
      ((HealthStatus.Degraded, HealthStatus.Up, false), HealthStatus.Up, true)
    )
  }

  coilixTest("archives a report on the blocking executor and indexes it on a fiber through the @Async proxy") {
    val archive = bean[JobArchive]
    for {
      line    <- archive.archive("test")
      _       <- archive.index("test")
      running <- bean[AsyncTasks].running.iterateUntil(_ == 0).timeout(5.seconds)
    } yield assertEquals(
      (ProxiedBean.unwrap(archive).isInstanceOf[FileJobArchive], line.contains("archived on coilix-blocking-"), running),
      (true, true, 0)
    )
  }

  coilixTest("counts the modules of the fleet with an fs2 stream") {
    bean[ModuleCensus].count.map(counts => assertEquals(counts, Map("engine" -> 2, "abs" -> 2, "immobilizer" -> 1)))
  }

  coilixTest("exports the fault codes of the fleet with a background processor on two shards") {
    val processors = bean[ProcessorManager]
    for {
      completed <- completed(processors)
      shards    <- bean[ServiceDesk].exportShards
    } yield {
      assert(completed)
      assertEquals(bean[FaultLedger].faults, Map(vin -> List("P0301", "P0420", "C0035"), Vin("TMBJJ7NE8J0000002") -> Nil))
      assertEquals(
        processors.topology.processors.map(processor => (processor.id, processor.shards.map(_.shard))),
        List(
          (WorkshopProcessor.FaultCodeExport, List(0, 1)),
          (WorkshopProcessor.FaultTally, List(0)),
          (WorkshopProcessor.FleetRegistryUpload, List(0)),
          (WorkshopProcessor.PartsDeskIntake, List(0)),
          (WorkshopProcessor.VehicleCheckIn, List(0)),
          (WorkshopProcessor.WarrantyClaimReview, List(0))
        )
      )
      assertEquals((beanOption[FaultCodeExport], shards), (None, "0 Completed, 1 Completed"))
    }
  }

  coilixTest("counts the exported vehicles of each shard and watches the shards through processor events") {
    val processors = bean[ProcessorManager]
    for {
      _       <- completed(processors)
      status  <- ProcessorError.raised(processors.status(WorkshopProcessor.FaultCodeExport))
      watched <- watchedUntilCompleted(bean[ProcessorWatch])
    } yield {
      assertEquals(status.shards.map(_.counters.processed).sum, 2L)
      assert(status.shards.forall(_.counters.processingTime.count == 1), status.toString)
      assertEquals(
        watched.view.filterKeys(_.startsWith("fault-code-export")).toMap,
        Map("fault-code-export#0" -> WorkerState.Completed, "fault-code-export#1" -> WorkerState.Completed)
      )
    }
  }

  coilixTest("approves warranty claims one by one and sends the rejected ones to dead letters") {
    val processors = bean[ProcessorManager]
    val desk       = bean[WarrantyDesk]
    for {
      reviewed <- awaitedStatus(processors, WorkshopProcessor.WarrantyClaimReview)(_.all(WorkerState.Completed))
      approved <- desk.approvedClaims
      rejected <- desk.rejectedClaims
    } yield {
      assertEquals(approved, List(s"${vin.value}/P0301", s"${vin.value}/P0420"))
      assertEquals(rejected, List(s"${vin.value}/C0035: Claim ${vin.value}/C0035 is rejected: chassis faults are not covered"))
      assertEquals(reviewed.shards.map(shard => (shard.counters.processed, shard.counters.deadLettered)), List((2L, 1L)))
      assertEquals(
        processors.processors.find(_.id == WorkshopProcessor.WarrantyClaimReview).flatMap(_.settings.failures).flatMap(_.poison),
        Some(PoisonRule(3, FailureDecision.DeadLetter))
      )
      assertEquals(bean[ErrorClassifier].classify(ClaimRejectedException(WarrantyClaim(vin, "C0035"), "x")), ErrorClass.Permanent)
    }
  }

  coilixTest("collects the fault codes of each vehicle in a state and posts the summary when the scan is complete") {
    for {
      _         <- awaitedStatus(bean[ProcessorManager], WorkshopProcessor.FaultTally)(_.all(WorkerState.Completed))
      summaries <- bean[FaultSummaryBoard].summaries
    } yield assertEquals(
      summaries,
      List(FaultSummary(vin, List("P0301", "P0420", "C0035")), FaultSummary(Vin("TMBJJ7NE8J0000002"), Nil))
    )
  }

  coilixTest("pauses the check-in while the bays are closed, which degrades the health, and resumes it") {
    val maintenance = bean[BayMaintenance]
    for {
      _      <- awaitedStatus(bean[ProcessorManager], WorkshopProcessor.VehicleCheckIn)(_.all(WorkerState.Running))
      closed <- ProcessorError.raised(maintenance.closeBays)
      paused <- ProcessorError.raised(bean[ProcessorManager].status(WorkshopProcessor.VehicleCheckIn))
      _      <- ProcessorError.raised(maintenance.openBays)
      opened <- awaitedStatus(bean[ProcessorManager], WorkshopProcessor.VehicleCheckIn)(_.all(WorkerState.Running))
    } yield {
      assertEquals((closed.status, closed.reasons), (HealthStatus.Degraded, List("vehicle-check-in#0 is Paused")))
      assert(paused.all(WorkerState.Paused) && opened.all(WorkerState.Running))
    }
  }

  coilixTest("lets the staff use the service board by the access annotations of its operations") {
    val gate     = bean[ServiceBoardGate]
    val mechanic = Principal("u-1", "ann", realmRoles = Set("mechanic"))
    val foreman  = Principal("u-2", "bob", realmRoles = Set("foreman"))
    for {
      jobs    <- gate.check("openJobs", Some(mechanic))
      denied  <- gate.check("close", Some(mechanic))
      closing <- gate.check("close", Some(foreman))
      hours   <- gate.check("openingHours", None)
      anybody <- gate.check("openJobs", None)
    } yield {
      assertEquals((jobs, closing, hours), (AccessDecision.Granted, AccessDecision.Granted, AccessDecision.Granted))
      assertEquals(denied, AccessDecision.Forbidden(Set.empty, Set(ServiceJobs.Close)))
      assertEquals(anybody, AccessDecision.Unauthenticated)
    }
  }

  coilixTest("uploads the fleet to the registry of the manufacturer in one batch") {
    for {
      uploaded <- awaitedStatus(bean[ProcessorManager], WorkshopProcessor.FleetRegistryUpload)(_.all(WorkerState.Completed))
      batches  <- bean[FleetRegistry].batches
    } yield {
      assertEquals(batches, List(List(vin, Vin("TMBJJ7NE8J0000002"))))
      assertEquals(uploaded.shards.map(_.counters.processed), List(2L))
    }
  }

  coilixTest("saves the batch of checked-in vehicles waiting in the stream when the processor stops") {
    val checkIns = bean[CheckInLog]
    for {
      arrived <- awaitArrivals(checkIns)
      before  <- IO(checkIns.batches)
      result  <- ProcessorError.raised(bean[ProcessorManager].stop(WorkshopProcessor.VehicleCheckIn))
    } yield {
      assert(arrived && result.isComplete, s"$result after ${checkIns.arrivals}")
      assertEquals((before, checkIns.batches), (Nil, List(List(vin, Vin("TMBJJ7NE8J0000002")))))
    }
  }

  coilixTest("turns the logs of the processors up and down at runtime, and reads the levels of application.yaml") {
    val desk = bean[TroubleshootingDesk]
    for {
      during     <- desk.investigateProcessors
      after      <- desk.closeInvestigation
      reflection <- bean[LogLevels].levelOf("org.reflections.Reflections")
    } yield assertEquals((during, after, reflection), (LogLevel.Debug, LogLevel.Info, LogLevel.Warn))
  }

  coilixTest("the workshop runs its effects on the runtime of the test") {
    IO(assert(bean[IORuntime] eq munitIORuntime))
  }

  private val vin = Vin("WVWZZZ1KZ6W000001")

  private def awaitArrivals(checkIns: CheckInLog): IO[Boolean] =
    IO(checkIns.arrivals.size == 2)
      .flatMap(done => if (done) IO.pure(true) else IO.sleep(10.millis) *> awaitArrivals(checkIns))
      .timeoutTo(5.seconds, IO.pure(false))

  private def completed(processors: ProcessorManager): IO[Boolean] =
    processors
      .status(WorkshopProcessor.FaultCodeExport)
      .exists(_.all(WorkerState.Completed))
      .flatMap(done => if (done) IO.pure(true) else IO.sleep(10.millis) *> completed(processors))
      .timeoutTo(5.seconds, IO.pure(false))

  private def awaitedStatus(processors: ProcessorManager, id: WorkshopProcessor)(
    done: ProcessorStatus => Boolean
  ): IO[ProcessorStatus] =
    ProcessorError
      .raised(processors.status(id))
      .flatMap(status => if (done(status)) IO.pure(status) else IO.sleep(10.millis) *> awaitedStatus(processors, id)(done))
      .timeout(5.seconds)

  test("connects the diagnostic station with ServiceLifecycle while the workshop is open") {
    for {
      opened <- summon[CoilixTestSetup].resource.use(context => stationState(context.getBean[DiagnosticStation]))
      closed <- opened._1.isConnected
    } yield assertEquals((opened._2, closed), (true, false))
  }

  private def stationState(station: DiagnosticStation): IO[(DiagnosticStation, Boolean)] =
    station.isConnected.map(connected => (station, connected))

  coilixTest("asks every workshop for its free lifts through the cluster, here only this one") {
    bean[LiftNetwork].freeLifts.map(free => assertEquals(free, 2))
  }

  test("two workshops on one in-memory network add up the free lifts of both") {
    InMemoryClusterNetwork.create.flatMap { network =>
      (workshop(network, 0), workshop(network, 1)).tupled.use((first, second) =>
        (first.getBean[LiftNetwork].freeLifts, second.getBean[Cluster].coordinator).tupled
      )
    }.map((free, coordinator) => assertEquals((free, coordinator.index), (4, 0)))
  }

  private def workshop(network: InMemoryClusterNetwork, index: Int): ResourceIO[ConfigurableApplicationContext] =
    summon[CoilixTestSetup]
      .withProperties(
        "coilix.cluster.identity"      -> "static",
        "coilix.cluster.replicas"      -> "2",
        "coilix.cluster.replica-index" -> index.toString,
        "coilix.cluster.transport"     -> "in-memory"
      )
      .addBean(network)
      .resource

  private def watchedUntilCompleted(watch: ProcessorWatch): IO[Map[String, WorkerState]] =
    watch.latest.flatMap(states =>
      if (exportCompleted(states)) IO.pure(states) else IO.sleep(10.millis) *> watchedUntilCompleted(watch)
    ).timeoutTo(5.seconds, watch.latest)

  private def exportCompleted(states: Map[String, WorkerState]): Boolean =
    List(0, 1).forall(shard => states.get(s"fault-code-export#$shard").contains(WorkerState.Completed))

  private def portalCheck(context: ConfigurableApplicationContext): IO[(PortalSession, List[String])] =
    context.getBean[RecallCheck].openRecalls.map(lines => (context.getBean[PortalSession], lines))
}
