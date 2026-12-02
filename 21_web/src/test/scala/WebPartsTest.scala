package dev.coilix.web

import com.typesafe.config.ConfigFactory
import dev.coilix.common.validation.Violation
import dev.coilix.config.Environment
import dev.coilix.config.TypesafeConfigTree
import dev.coilix.i18n.BundleTranslator
import dev.coilix.i18n.MessageBundle
import dev.coilix.security.Principal
import java.nio.charset.StandardCharsets
import java.util.Locale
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

  test("writes a problem and its violations in the language of the reader that the translator knows") {
    val polish     = Locale.forLanguageTag("pl")
    val translator = BundleTranslator(
      Locale.ENGLISH,
      List(Locale.ENGLISH, polish),
      Map(
        polish -> MessageBundle(
          Map("coilix.web.validation" -> "Żądanie łamie swoje reguły", "note.blank" -> "Notatka {field} jest pusta")
        )
      )
    )
    val problem    =
      HttpProblem.invalid(List(Violation("note.blank", "The note is blank", List("field" -> "note"), Some("note"))))
    for {
      inPolish  <- textOf(problem.response("req-8", translator, List("de", "pl-PL")))
      inEnglish <- textOf(problem.response("req-9", translator, List("de")))
    } yield {
      assertEquals(
        inPolish,
        (
          Some("pl"),
          """{"type":"about:blank","status":400,"code":"coilix.web.validation","detail":"Żądanie łamie swoje reguły","errorId":"req-8","arguments":{},"violations":[{"code":"note.blank","message":"Notatka note jest pusta","path":"note","arguments":{"field":"note"}}]}"""
        )
      )
      assertEquals(inEnglish._1, Some("en"))
      assert(inEnglish._2.contains("\"detail\":\"The request breaks its rules\""), inEnglish._2)
    }
  }

  private def textOf(response: HttpResponse) =
    response.body.compile.to(Array).map(bytes => (response.header("content-language"), String(bytes, StandardCharsets.UTF_8)))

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
              |  cors.allowed-origins = "https://a.example, https://b.example", cors.allowed-methods = "get, Post",
              |  disabled-endpoints = "VehicleApi.remove" }""".stripMargin
          )
        )
      )
    )
    assertEquals((settings.port, settings.drainDelay, settings.managementEnabled), (9090, 5.seconds, false))
    assertEquals(settings.corsOrigins, Set("https://a.example", "https://b.example"))
    assertEquals(settings.corsMethods, List(HttpMethod.Get, HttpMethod.Post))
    assertEquals(settings.disabledEndpoints, Set("VehicleApi.remove"))
    assertEquals(settings.secretHeaders, Set("authorization", "cookie", "set-cookie"))
  }
}
