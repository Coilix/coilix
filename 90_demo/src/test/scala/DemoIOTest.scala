package dev.coilix.demo

import cats.data.EitherT
import cats.effect.IO
import cats.effect.Ref
import cats.effect.unsafe.IORuntime
import cats.syntax.all.*
import com.nimbusds.jwt.JWTClaimsSet
import dev.coilix.cache.Cache
import dev.coilix.cache.Caches
import dev.coilix.cluster.Cluster
import dev.coilix.cluster.InMemoryClusterNetwork
import dev.coilix.common.ResourceIO
import dev.coilix.concurrency.AsyncTasks
import dev.coilix.context.ConfigurableApplicationContext
import dev.coilix.context.ProxiedBean
import dev.coilix.demo.access.AccessError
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
import dev.coilix.demo.workshop.FleetCompanies
import dev.coilix.demo.workshop.FleetRegistry
import dev.coilix.demo.workshop.JobArchive
import dev.coilix.demo.workshop.JobNotes
import dev.coilix.demo.workshop.LiftBoard
import dev.coilix.demo.workshop.LiftNetwork
import dev.coilix.demo.workshop.ModuleCensus
import dev.coilix.demo.workshop.PortalSession
import dev.coilix.demo.workshop.ProcessorWatch
import dev.coilix.demo.workshop.RecallBoard
import dev.coilix.demo.workshop.RecallBriefing
import dev.coilix.demo.workshop.RecallCheck
import dev.coilix.demo.workshop.RecallPortal
import dev.coilix.demo.workshop.ServiceDesk
import dev.coilix.demo.workshop.ServiceJobLedger
import dev.coilix.demo.workshop.ServiceJobView
import dev.coilix.demo.workshop.ServiceJobsGraph
import dev.coilix.demo.workshop.ServiceShift
import dev.coilix.demo.workshop.StaffAccounts
import dev.coilix.demo.workshop.TroubleshootingDesk
import dev.coilix.demo.workshop.WarrantyClaim
import dev.coilix.demo.workshop.WarrantyDesk
import dev.coilix.demo.workshop.WorkshopProcessor
import dev.coilix.demo.workshop.WorkshopRole
import dev.coilix.diagnostics.Health
import dev.coilix.diagnostics.HealthStatus
import dev.coilix.keycloak.KeycloakTestRealm
import dev.coilix.keycloak.RealmIntrospection
import dev.coilix.keycloak.TokenIntrospector
import dev.coilix.keycloak.admin.KeycloakAdminClients
import dev.coilix.keycloak.admin.model.UserId
import dev.coilix.keycloak.admin.model.WorkflowId
import dev.coilix.logging.LogLevel
import dev.coilix.logging.LogLevels
import dev.coilix.metrics.MetricsExposition
import dev.coilix.processing.ErrorClass
import dev.coilix.processing.ErrorClassifier
import dev.coilix.processing.FailureDecision
import dev.coilix.processing.PoisonRule
import dev.coilix.processing.ProcessorError
import dev.coilix.processing.ProcessorManager
import dev.coilix.processing.ProcessorStatus
import dev.coilix.processing.WorkerState
import dev.coilix.security.AuthenticationError
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixIOTestSetup.*
import dev.coilix.testkit.CoilixTestSetup
import dev.coilix.web.Status
import dev.coilix.web.WebServer
import dev.coilix.web.WebTestClient
import io.circe.Json
import munit.CatsEffectSuite
import sangria.execution.Executor
import sangria.marshalling.circe.CirceResultMarshaller
import sangria.parser.QueryParser
import scala.concurrent.ExecutionContext
import scala.concurrent.duration.DurationInt
import scala.io.Source

final class DemoIOTest extends CatsEffectSuite with CoilixIOSuite {
  private given CoilixTestSetup = CoilixTestSetup.forApplication[DemoApplication.type]

  coilixTest("answers GraphQL queries about the open jobs with types from the GraphQL handles") {
    val ledger = bean[ServiceJobLedger]
    for {
      jobs    <- graphQL(ledger, "{ jobs { vin task sameVehicle notes { handover } } }")
      preview <-
        graphQL(
          ledger,
          """{ preview(job: "WVWZZZ1KZ6W000001 brakes", change: {handover: {value: "Ready at 5"}}) { handover internal } }"""
        )
    } yield {
      assertEquals(
        jobs.hcursor.downField("data").downField("jobs").downArray.downField("vin").as[String],
        Right("WVWZZZ1KZ6W000001")
      )
      assertEquals(jobs.hcursor.downField("data").downField("jobs").downArray.downField("sameVehicle").as[Int], Right(0))
      assertEquals(
        preview,
        Json.obj("data" -> Json.obj("preview" -> Json.obj("handover" -> Json.fromString("Ready at 5"), "internal" -> Json.Null)))
      )
    }
  }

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

  coilixTest(
    "keeps the recall details of a vehicle with @Cacheable, asks again for an unknown one and forgets them with @CacheEvict"
  ) {
    val portal  = bean[RecallPortal]
    val golf    = Vin("WVWZZZ1KZ6W000001")
    val unknown = Vin("ZZZZZZZZZZZZZZZZZ")
    for {
      first   <- portal.details(golf).value
      again   <- portal.details(golf).value
      missing <- portal.details(unknown).value *> portal.details(unknown).value
      _       <- portal.refresh
      fresh   <- portal.details(golf).value
    } yield {
      assertEquals(
        (first, again, missing),
        (Right("WVWZZZ1KZ6W000001: no open recalls in 2026-11 (call 1)"), first, Left(AccessError.UnknownVehicle))
      )
      assertEquals((fresh, portal.asked), (Right("WVWZZZ1KZ6W000001: no open recalls in 2026-11 (call 4)"), 4))
    }
  }

  coilixTest("asks the portal about each vehicle once while its answer is kept in the cache") {
    for {
      _          <- bean[RecallCheck].openRecalls
      again      <- bean[RecallCheck].openRecalls
      statistics <- bean[Cache[Vin, String]].statistics
    } yield {
      assertEquals(again.size, 2)
      assertEquals(statistics.loadSuccesses, 2L)
      assert(statistics.hits >= 2, statistics)
      assertEquals(bean[Caches].settings.of("recall-answers").timeToLive, Some(1.hour))
    }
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

  coilixTest("serves the service board over HTTP to the staff by their Keycloak tokens and roles") {
    bean[WebServer].application.map(WebTestClient(_)).flatMap { client =>
      for {
        ann     <- staffToken("staff-1", "ann", "mechanic")
        bob     <- staffToken("staff-2", "bob", "foreman")
        dora    <- staffToken("staff-4", "dora", "mechanic")
        erik    <- staffToken("staff-5", "erik", "mechanic")
        forged  <- KeycloakTestRealm.generate(northside.name, northside.issuer).flatMap(_.token("staff-9", "eve", Set("foreman")))
        hours   <- client.get("/service-board/hours")
        nobody  <- client.get("/service-board/jobs")
        refused <- client.get("/service-board/jobs", "Authorization" -> s"Bearer $forged")
        jobs    <- client.get("/service-board/jobs", ann)
        denied  <- client.post("/service-board/jobs/TMBJJ7NE8J0000002%20wheel-alignment/close", "", ann)
        closed  <- client.post("/service-board/jobs/TMBJJ7NE8J0000002%20wheel-alignment/close", "", bob)
        unknown <- client.post("/service-board/jobs/nothing/close", "", bob, "Accept-Language" -> "pl")
        after   <- client.get("/service-board/jobs", bob)
        leave   <- client.get("/service-board/jobs", dora, "Accept-Language" -> "pl")
        polish  <- client.get("/service-board/jobs/count", bob, "Accept-Language" -> "pl-PL,pl;q=0.9")
        english <- client.get("/service-board/jobs/count", bob, "Accept-Language" -> "de, en;q=0.5")
        lead    <- client.post("/service-board/jobs/WVWZZZ1KZ6W000001%20brakes/close", "", erik)
      } yield {
        assertEquals(lead.status, Status.NoContent)
        assertEquals((polish.body, english.body), ("1 otwarte zlecenie", "1 open job"))
        assertEquals((hours.status, hours.body), (Status.Ok, "Mon-Fri 7:00-18:00"))
        assertEquals(
          (nobody.status, refused.status, denied.status, closed.status, unknown.status),
          (Status.Unauthorized, Status.Unauthorized, Status.Forbidden, Status.NoContent, Status.NotFound)
        )
        assertEquals(
          jobs.body.linesIterator.toList,
          List("Open jobs for ann:", "WVWZZZ1KZ6W000001 brakes", "TMBJJ7NE8J0000002 wheel-alignment")
        )
        assertEquals(after.body.linesIterator.toList, List("Open jobs for bob (foreman):", "WVWZZZ1KZ6W000001 brakes"))
        assertEquals(leave.status, Status.Forbidden)
        assert(leave.body.contains("\"detail\":\"dora jest na urlopie\""), leave.body)
        assert(unknown.body.contains("\"code\":\"workshop.unknown.job\""), unknown.body)
        assert(unknown.body.contains("\"detail\":\"Brak otwartego zlecenia nothing\""), unknown.body)
        assertEquals(unknown.header("content-language"), Some("pl"))
      }
    }
  }

  test("serves the service board to a lightweight Keycloak token completed by token introspection") {
    val board = "https://login.northside-garage.example/realms/northside/protocol/openid-connect/token/introspect"
    val introspector: TokenIntrospector = (endpoint: RealmIntrospection, _: String) =>
      if (endpoint.uri == board && endpoint.clientId == "service-board-api")
        EitherT.rightT[IO, AuthenticationError](
          JWTClaimsSet
            .Builder()
            .issuer(northside.issuer)
            .subject("staff-3")
            .claim("preferred_username", "cleo")
            .claim("realm_access", java.util.Map.of("roles", java.util.List.of("mechanic")))
            .build
        )
      else EitherT.leftT[IO, JWTClaimsSet](AuthenticationError.Unavailable(s"asked $endpoint"))
    CoilixTestSetup
      .forApplication[DemoApplication.type]
      .replaceBean[TokenIntrospector](introspector)
      .withIORuntime(munitIORuntime)
      .useIO {
        (bean[WebServer].application.map(WebTestClient(_)), northside.lightweightToken()).tupled.flatMap { (client, token) =>
          client.get("/service-board/jobs", "Authorization" -> s"Bearer $token")
        }
      }
      .map { jobs =>
        assertEquals(jobs.status, Status.Ok)
        assertEquals(jobs.body.linesIterator.toList.headOption, Some("Open jobs for cleo:"))
      }
  }

  coilixTest("sends the card of a job and edits its notes as JSON") {
    val job  = "/service-board/jobs/WVWZZZ1KZ6W000001%20brakes"
    val edit = """{"handover":{"value":"Pads replaced"},"internal":null}"""
    bean[WebServer].application.map(WebTestClient(_)).flatMap { client =>
      for {
        ann     <- staffToken("staff-1", "ann", "mechanic")
        edited  <- client.patch(s"$job/notes", edit, ann)
        cleared <- client.patch(s"$job/notes", """{"handover":{"value":null}}""", ann)
        card    <- client.get(job, ann)
        own     <- client.get("/service-board/jobs/TMBJJ7NE8J0000002%20wheel-alignment", ann)
        invalid <- client.patch(s"$job/notes", """{"handover":"Pads"}""", ann)
      } yield {
        assertEquals((edited.status, edited.header("content-type")), (Status.Ok, Some("application/json")))
        assertEquals(edited.body, """{"handover":"Pads replaced","internal":null}""")
        assertEquals(cleared.body, """{"handover":null,"internal":null}""")
        assertEquals(
          card.body,
          List(
            """{"vin":"WVWZZZ1KZ6W000001","task":"brakes","vehicleSystem":"Brakes",""",
            """"notes":{"handover":null,"internal":null},"link":"/service-board/jobs/WVWZZZ1KZ6W000001%20brakes"}"""
          ).mkString
        )
        assertEquals(
          own.body,
          List(
            """{"vin":"TMBJJ7NE8J0000002","task":"wheel-alignment","vehicleSystem":null,""",
            """"notes":{"handover":null,"internal":null},"link":"/service-board/jobs/TMBJJ7NE8J0000002%20wheel-alignment"}"""
          ).mkString
        )
        assertEquals(invalid.status, Status.BadRequest)
        assert(invalid.body.contains("at .handover"), invalid.body)
      }
    }
  }

  coilixTest("records events of a job read from JSON whose discriminator fields name the cases") {
    val job = "/service-board/jobs/WVWZZZ1KZ6W000001%20brakes/events"
    bean[WebServer].application.map(WebTestClient(_)).flatMap { client =>
      for {
        ann      <- staffToken("staff-1", "ann", "mechanic")
        ordered  <- client.post(job, """{"type":"parts-ordered","part":"brake pads"}""", ann)
        paused   <- client.post(job, """{"type":"on-hold","cause":{"kind":"waiting-for-parts","part":"pads"}}""", ann)
        approval <- client.post(job, """{"type":"paused","cause":{"kind":"approval"}}""", ann)
        resumed  <- client.post(job, """{"type":"resumed"}""", ann)
        unknown  <- client.post(job, """{"type":"teleported"}""", ann)
      } yield {
        assertEquals(ordered.body, """{"handover":null,"internal":"PartsOrdered: brake pads"}""")
        assertEquals((paused.status, approval.status), (Status.Ok, Status.Ok))
        assertEquals(
          resumed.body,
          List(
            """{"handover":null,"internal":"PartsOrdered: brake pads; Paused: waiting for pads;""",
            """Paused: waiting for the approval of the costs; Resumed"}"""
          ).mkString(" ")
        )
        assertEquals(unknown.status, Status.BadRequest)
        assert(unknown.body.contains("parts-ordered"), unknown.body)
      }
    }
  }

  coilixTest("shows closed jobs, unrecognized tasks, requests, caches, tokens and processors in the Prometheus metrics") {
    val job = "/service-board/jobs/TMBJJ7NE8J0000002%20wheel-alignment"
    bean[WebServer].application.map(WebTestClient(_)).flatMap { client =>
      for {
        bob     <- staffToken("staff-2", "bob", "foreman")
        _       <- client.get(job, bob) *> client.post(s"$job/close", "", bob)
        _       <- awaitedStatus(bean[ProcessorManager], WorkshopProcessor.VehicleCheckIn)(_.all(WorkerState.Running))
        golf     = Vin("WVWZZZ1KZ6W000001")
        _       <- bean[RecallPortal].details(golf).value *> bean[RecallPortal].details(golf).value
        metrics <- bean[MetricsExposition].render
      } yield {
        assertEquals(bean[MetricsExposition].contentType, "text/plain; version=0.0.4; charset=utf-8")
        assert(metrics.contains("# TYPE workshop_jobs_closed_total counter\n"), metrics)
        assert(metrics.contains("workshop_jobs_closed_total 1\n"), metrics)
        assert(metrics.contains("coilix_unrecognized_values_total{kind=\"ServiceTask\",value=\"wheel-alignment\"} 1\n"), metrics)
        assert(
          metrics.contains(
            "http_server_request_duration_seconds_count{method=\"POST\",route=\"/service-board/jobs/{job}/close\",status=\"204\"} 1\n"
          ),
          metrics
        )
        assert(metrics.contains("coilix_processing_received_total{processor=\"vehicle-check-in\",shard=\"0\"}"), metrics)
        assert(metrics.contains("coilix_cache_requests_total{cache=\"recall-details\",result=\"hit\"}"), metrics)
        assert(metrics.contains("coilix_cache_size{cache=\"recall-details\"}"), metrics)
        assert(!metrics.contains("coilix_cache_evictions_total"), metrics)
        assert(metrics.contains("coilix_keycloak_tokens_total{realm=\"northside\",result=\"valid\"}"), metrics)
      }
    }
  }

  test("opens the Keycloak account of a new mechanic through the Admin API") {
    Ref.of[IO, List[String]](Nil).flatMap { calls =>
      val keycloak = NorthsideKeycloak(calls)
      keycloak.clients.flatMap { clients =>
        CoilixTestSetup
          .forApplication[DemoApplication.type]
          .replaceBean[KeycloakAdminClients](clients)
          .withIORuntime(munitIORuntime)
          .useIO(bean[StaffAccounts].hire("ola", "ola@northside.example", WorkshopRole.Mechanic).value)
      }.product(calls.get)
    }.map { (hired, recorded) =>
      assertEquals(hired, Right(UserId("u-42")))
      assertEquals(
        recorded,
        List(
          "POST /realms/master/protocol/openid-connect/token",
          "POST /admin/realms/northside/users",
          "GET /admin/realms/northside/roles/mechanic",
          "POST /admin/realms/northside/users/u-42/role-mappings/realm",
          "PUT /admin/realms/northside/users/u-42/execute-actions-email"
        )
      )
    }
  }

  test("gives the workshop board a new client secret through the Admin API") {
    Ref.of[IO, List[String]](Nil).flatMap { calls =>
      NorthsideKeycloak(calls).clients.flatMap { clients =>
        CoilixTestSetup
          .forApplication[DemoApplication.type]
          .replaceBean[KeycloakAdminClients](clients)
          .withIORuntime(munitIORuntime)
          .useIO(bean[StaffAccounts].rotateBoardSecret.value)
      }.product(calls.get)
    }.map { (secret, recorded) =>
      assertEquals(secret.map(_.value), Right("board-secret-2"))
      assertEquals(
        recorded.drop(1),
        List("GET /admin/realms/northside/clients", "POST /admin/realms/northside/clients/c-board/client-secret")
      )
    }
  }

  test("makes new staff set up a one-time password through the required actions of the realm") {
    Ref.of[IO, List[String]](Nil).flatMap { calls =>
      NorthsideKeycloak(calls).clients.flatMap { clients =>
        CoilixTestSetup
          .forApplication[DemoApplication.type]
          .replaceBean[KeycloakAdminClients](clients)
          .withIORuntime(munitIORuntime)
          .useIO(bean[StaffAccounts].requireOtp.value)
      }.product(calls.get)
    }.map { (done, recorded) =>
      assertEquals(done, Right(()))
      assertEquals(
        recorded.drop(1),
        List(
          "GET /admin/realms/northside/authentication/required-actions/CONFIGURE_TOTP",
          "PUT /admin/realms/northside/authentication/required-actions/CONFIGURE_TOTP"
        )
      )
    }
  }

  test("unlocks the account of a mechanic that brute force detection locked") {
    Ref.of[IO, List[String]](Nil).flatMap { calls =>
      NorthsideKeycloak(calls).clients.flatMap { clients =>
        CoilixTestSetup
          .forApplication[DemoApplication.type]
          .replaceBean[KeycloakAdminClients](clients)
          .withIORuntime(munitIORuntime)
          .useIO(bean[StaffAccounts].unlock("ola").value)
      }.product(calls.get)
    }.map { (unlocked, recorded) =>
      assertEquals(unlocked, Right(true))
      assertEquals(
        recorded.drop(1),
        List("GET /admin/realms/northside/users", "DELETE /admin/realms/northside/attack-detection/brute-force/users/u-42")
      )
    }
  }

  test("creates the workflow that disables dormant staff accounts") {
    Ref.of[IO, List[String]](Nil).flatMap { calls =>
      NorthsideKeycloak(calls).clients.flatMap { clients =>
        CoilixTestSetup
          .forApplication[DemoApplication.type]
          .replaceBean[KeycloakAdminClients](clients)
          .withIORuntime(munitIORuntime)
          .useIO(bean[StaffAccounts].disableDormantAccounts.value)
      }.product(calls.get)
    }.map { (created, recorded) =>
      assertEquals(created, Right(WorkflowId("w-dormant")))
      assertEquals(recorded.drop(1), List("POST /admin/realms/northside/workflows"))
    }
  }

  test("ends the sessions of a mechanic and translates the sign-in page of the workshop") {
    Ref.of[IO, List[String]](Nil).flatMap { calls =>
      NorthsideKeycloak(calls).clients.flatMap { clients =>
        CoilixTestSetup
          .forApplication[DemoApplication.type]
          .replaceBean[KeycloakAdminClients](clients)
          .withIORuntime(munitIORuntime)
          .useIO {
            val accounts = bean[StaffAccounts]
            (accounts.signOut("ola"), accounts.translateSignIn("pl", Map("loginTitle" -> "Warsztat Northside"))).tupled.value
          }
      }.product(calls.get)
    }.map { (done, recorded) =>
      assertEquals(done, Right((1, ())))
      assertEquals(
        recorded.drop(1),
        List(
          "GET /admin/realms/northside/users",
          "GET /admin/realms/northside/users/u-42/sessions",
          "DELETE /admin/realms/northside/sessions/s1",
          "POST /admin/realms/northside/localization/pl"
        )
      )
    }
  }

  test("asks the authorization services of the board whether a mechanic may close job cards") {
    Ref.of[IO, List[String]](Nil).flatMap { calls =>
      NorthsideKeycloak(calls).clients.flatMap { clients =>
        CoilixTestSetup
          .forApplication[DemoApplication.type]
          .replaceBean[KeycloakAdminClients](clients)
          .withIORuntime(munitIORuntime)
          .useIO(bean[StaffAccounts].mayUseJobCards("ola", "close").value)
      }.product(calls.get)
    }.map { (allowed, recorded) =>
      assertEquals(allowed, Right(true))
      assertEquals(
        recorded.drop(1),
        List(
          "GET /admin/realms/northside/users",
          "GET /admin/realms/northside/clients",
          "GET /admin/realms/northside/clients/c-board/authz/resource-server/resource/search",
          "POST /admin/realms/northside/clients/c-board/authz/resource-server/policy/evaluate"
        )
      )
    }
  }

  test("opens a fleet company as a Keycloak organization, invites its manager and lists its managers") {
    Ref.of[IO, List[String]](Nil).flatMap { calls =>
      NorthsideKeycloak(calls).clients.flatMap { clients =>
        CoilixTestSetup
          .forApplication[DemoApplication.type]
          .replaceBean[KeycloakAdminClients](clients)
          .withIORuntime(munitIORuntime)
          .useIO {
            val companies = bean[FleetCompanies]
            companies.open("Baltic Haulage", "baltic-haulage.example", "fleet@baltic-haulage.example")
              .flatMap(companies.managers)
              .value
          }
      }.product(calls.get)
    }.map { (managers, recorded) =>
      assertEquals(managers, Right(List("marta")))
      assertEquals(
        recorded.drop(1),
        List(
          "POST /admin/realms/northside/organizations",
          "POST /admin/realms/northside/organizations/o-baltic/members/invite-user",
          "GET /admin/realms/northside/organizations/o-baltic/members"
        )
      )
    }
  }

  test("lists the team of mechanics from their Keycloak group") {
    Ref.of[IO, List[String]](Nil).flatMap { calls =>
      NorthsideKeycloak(calls).clients.flatMap { clients =>
        CoilixTestSetup
          .forApplication[DemoApplication.type]
          .replaceBean[KeycloakAdminClients](clients)
          .withIORuntime(munitIORuntime)
          .useIO(bean[StaffAccounts].team(WorkshopRole.Mechanic).value)
      }
    }.assertEquals(Right(List("anna", "piotr")))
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

  private val northside: KeycloakTestRealm = KeycloakTestRealm.fromJwk(
    "northside",
    "https://login.northside-garage.example/realms/northside",
    Source.fromResource("keycloak/northside-signing-key.json").mkString
  )

  private def staffToken(subject: String, username: String, role: String): IO[(String, String)] =
    northside.token(subject, username, realmRoles = Set(role)).map(token => "Authorization" -> s"Bearer $token")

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

  private def graphQL(ledger: ServiceJobLedger, document: String): IO[Json] =
    for {
      parsed <- IO.fromTry(QueryParser.parse(document))
      open   <- ledger.open
      notes  <- ledger.notes.get
      shift   = ServiceShift(open.map(job => ServiceJobView(job, notes.getOrElse(job, JobNotes.empty))))
      result <- IO.fromFuture(IO(Executor.execute(ServiceJobsGraph.schema, parsed, shift)(using
                  ExecutionContext.global,
                  CirceResultMarshaller
                )))
    } yield result
}
