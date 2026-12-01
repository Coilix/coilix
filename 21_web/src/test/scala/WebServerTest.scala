package dev.coilix.web

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.testkit.CoilixContextOps
import dev.coilix.testkit.CoilixIOTestSetup.*
import dev.coilix.testkit.CoilixTestSetup
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest as JavaRequest
import java.net.http.HttpResponse as JavaResponse
import munit.CatsEffectSuite

final class WebServerTest extends CatsEffectSuite with CoilixContextOps {

  private val http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()

  private val servers = CoilixTestSetup
    .forPackages("dev.coilix.web.garage")
    .withProperties(
      "coilix.web.host"             -> "127.0.0.1",
      "coilix.web.port"             -> "0",
      "coilix.web.management.host"  -> "127.0.0.1",
      "coilix.web.management.port"  -> "0",
      "coilix.web.shutdown-timeout" -> "1s"
    )

  private def fetched(port: Int, path: String): IO[(Int, String)] =
    IO.blocking(http.send(
      JavaRequest.newBuilder(URI.create(s"http://127.0.0.1:$port$path")).GET().build(),
      JavaResponse.BodyHandlers.ofString()
    ))
      .map(response => (response.statusCode, response.body))

  test("serves the endpoints and the health on their own ports") {
    servers.withIORuntime(munitIORuntime).useIO {
      val server = bean[WebServer]
      for {
        api        <- server.port.map(_.getOrElse(fail("no api port")))
        management <- server.managementPort.map(_.getOrElse(fail("no management port")))
        hours      <- fetched(api, "/garage/hours")
        liveness   <- fetched(management, "/health/liveness")
        readiness  <- fetched(management, "/health/readiness")
        missing    <- fetched(management, "/garage/hours")
      } yield {
        assertNotEquals(api, management)
        assertEquals(hours, (200, "8-18"))
        assertEquals(liveness, (200, """{"status":"UP"}"""))
        assertEquals(readiness._1, 200)
        assertEquals(missing._1, 404)
      }
    }
  }

  test("starts neither server when both are switched off") {
    servers
      .withProperties("coilix.web.enabled" -> "false", "coilix.web.management.enabled" -> "false")
      .withIORuntime(munitIORuntime)
      .useIO((bean[WebServer].port, bean[WebServer].managementPort).tupled)
      .map(ports => assertEquals(ports, (None, None)))
  }

  test("reports the server as not ready once it is stopping") {
    IO.ref(false).map(WebReadiness(_)).flatMap { readiness =>
      (readiness.state, readiness.markStopping *> readiness.state).tupled.map { (before, after) =>
        assertEquals((before.status.toString, after.status.toString), ("Up", "Down"))
      }
    }
  }
}
