package dev.coilix.web.circe

import cats.effect.IO
import dev.coilix.testkit.CoilixContextOps
import dev.coilix.testkit.CoilixIOTestSetup.*
import dev.coilix.testkit.CoilixTestSetup
import dev.coilix.web.Status
import dev.coilix.web.TestResponse
import dev.coilix.web.WebTestClient
import munit.CatsEffectSuite

final class JsonBodiesTest extends CatsEffectSuite with CoilixContextOps {

  private val bookings =
    CoilixTestSetup.forPackages("dev.coilix.web.circe.bookings").withProperties(
      "coilix.web.enabled"            -> "false",
      "coilix.web.management.enabled" -> "false"
    )

  private def call(send: WebTestClient => IO[TestResponse]): IO[TestResponse] =
    bookings.withIORuntime(munitIORuntime).useIO(WebTestClient.of(summon).flatMap(send))

  test("reads a JSON body into a type with a handle and writes the answer as JSON") {
    call(_.post("/bookings", """{"customer":"Ann","slot":9,"service":"Inspection"}""")).map { response =>
      assertEquals(response.status, Status.Created)
      assertEquals(response.header("content-type"), Some("application/json"))
      assertEquals(response.body, """{"customer":"Ann","slot":9,"service":"Inspection"}""")
    }
  }

  test("writes and reads lists of types with handles as JSON arrays") {
    for {
      listed <- call(_.get("/bookings"))
      booked <- call(_.post("/bookings/batch", """[{"customer":"Ann","slot":9,"service":"Tyres"}]"""))
    } yield {
      assertEquals(listed.body, """[{"customer":"Ann","slot":8,"service":"Tyres"}]""")
      assertEquals(booked.body, "booked 1")
    }
  }

  test("keeps a String body as plain text") {
    call(_.post("/bookings/notes", "call back")).map { response =>
      assertEquals((response.body, response.header("content-type")), ("noted: call back", Some("text/plain; charset=utf-8")))
    }
  }

  test("answers a body without a required field with 400 and the path of the field") {
    call(_.post("/bookings", """{"customer":"Ann","service":"Tyres"}""")).map { response =>
      assertEquals(response.status, Status.BadRequest)
      assert(response.body.contains("\"code\":\"coilix.web.bad.body\""), response.body)
      assert(response.body.contains("Missing required field at .slot"), response.body)
    }
  }

  test("answers a value rejected by its value type with 400 and the message of the check") {
    call(_.post("/bookings", """{"customer":"Ann","slot":3,"service":"Tyres"}""")).map { response =>
      assertEquals(response.status, Status.BadRequest)
      assert(response.body.contains("\"reason\":\"The workshop books hours 7 to 18, not 3 at .slot\""), response.body)
    }
  }

  test("answers a body that is not JSON with 400") {
    call(_.post("/bookings", "{customer")).map { response =>
      assertEquals(response.status, Status.BadRequest)
      assert(response.body.contains("Not valid JSON"), response.body)
    }
  }
}
