package dev.coilix.web

import com.typesafe.config.ConfigFactory
import dev.coilix.config.Environment
import dev.coilix.config.TypesafeConfigTree
import dev.coilix.security.Principal
import java.nio.charset.StandardCharsets
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class WebPartsTest extends CatsEffectSuite {

  test("matches paths to templates and decodes their variables") {
    val template = PathTemplate.of("/vehicles", "/{vin}/notes/{note}")
    assertEquals(template.toString, "/vehicles/{vin}/notes/{note}")
    assertEquals(template.variables, List("vin", "note"))
    assertEquals(template.matches("/vehicles/WVW%201/notes/7"), Some(Map("vin" -> "WVW 1", "note" -> "7")))
    assertEquals(template.matches("/vehicles/WVW1/plates/7"), None)
    assertEquals(template.matches("/vehicles/WVW1"), None)
  }

  test("orders the accepted languages by quality, then adds the locale of the principal") {
    val request = HttpRequest(HttpMethod.Get, "/", headers = Map("accept-language" -> "en;q=0.5, pl-PL, de;q=0.8, *"))
    val context = RequestContext.of("req-1", Some(Principal("u-1", "ann", locale = Some("cs"))), request)
    assertEquals(context.languages, List("pl-PL", "de", "en", "cs"))
  }

  test("writes problems as JSON with escaped text and the error id") {
    HttpProblem(Status.Conflict, "vehicle.locked", "Vehicle \"WVW1\"\nis locked", Map("vin" -> "WVW1"))
      .response("req-7")
      .body
      .compile
      .to(Array)
      .map { bytes =>
        assertEquals(
          String(bytes, StandardCharsets.UTF_8),
          """{"type":"about:blank","status":409,"code":"vehicle.locked","detail":"Vehicle \"WVW1\"\nis locked","errorId":"req-7","arguments":{"vin":"WVW1"}}"""
        )
      }
  }

  test("decodes parameters and refuses values of another kind") {
    val plates = ParamDecoder[String].map(_.toUpperCase)
    assertEquals(plates.decode("wa123"), Right("WA123"))
    assertEquals(ParamDecoder[Int].decode("x"), Left("'x' is not a whole number"))
  }

  test("reads the web settings with lists separated by commas") {
    val settings = WebSettings.from(
      Environment.of(
        TypesafeConfigTree(
          ConfigFactory.parseString(
            """coilix.web { port = 9090, drain-delay = 5s, management.enabled = false,
              |  cors.allowed-origins = "https://a.example, https://b.example", disabled-endpoints = "VehicleApi.remove" }""".stripMargin
          )
        )
      )
    )
    assertEquals((settings.port, settings.drainDelay, settings.managementEnabled), (9090, 5.seconds, false))
    assertEquals(settings.corsOrigins, Set("https://a.example", "https://b.example"))
    assertEquals(settings.disabledEndpoints, Set("VehicleApi.remove"))
    assertEquals(settings.secretHeaders, Set("authorization", "cookie", "set-cookie"))
  }
}
