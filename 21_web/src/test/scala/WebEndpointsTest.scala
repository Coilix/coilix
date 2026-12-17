package dev.coilix.web

import cats.effect.IO
import dev.coilix.context.ConfigurableApplicationContext
import dev.coilix.testkit.CoilixContextOps
import dev.coilix.testkit.CoilixIOTestSetup.*
import dev.coilix.testkit.CoilixTestSetup
import dev.coilix.web.garage.Technicians
import munit.CatsEffectSuite

final class WebEndpointsTest extends CatsEffectSuite with CoilixContextOps {

  private val garage =
    CoilixTestSetup.forPackages("dev.coilix.web.garage").withProperties(
      "coilix.web.enabled"            -> "false",
      "coilix.web.management.enabled" -> "false"
    )

  private def withClient[A](setup: CoilixTestSetup)(body: WebTestClient => IO[A]): IO[A] =
    setup.withIORuntime(munitIORuntime).useIO(client.flatMap(body))

  private def client(using context: ConfigurableApplicationContext): IO[WebTestClient] = WebTestClient.of(context)

  private val mechanic = "Authorization" -> "Bearer mechanic"

  private val foreman = "Authorization" -> "Bearer foreman"

  test("answers a public endpoint with the value of the method as 200") {
    withClient(garage)(_.get("/garage/hours")).map { response =>
      assertEquals((response.status, response.body), (Status.Ok, "8-18"))
      assertEquals(response.header("content-type"), Some("text/plain; charset=utf-8"))
    }
  }

  test("decodes path variables and optional and repeated query parameters") {
    withClient(garage)(_.get("/garage/bays/2?detail=true&tag=a&tag=b")).map(response =>
      assertEquals(response.body, "bay 2 detail true tags a,b")
    )
  }

  test("answers a parameter that cannot be decoded with 400 Problem Details") {
    withClient(garage)(_.get("/garage/bays/two")).map { response =>
      assertEquals((response.status, response.header("content-type")), (Status.BadRequest, Some("application/problem+json")))
      assert(response.body.contains("\"code\":\"coilix.web.bad.parameter\""), response.body)
      assert(response.body.contains("'two' is not a whole number"), response.body)
    }
  }

  test(
    "denies an endpoint without credentials, with invalid ones, with ones that cannot be checked and without the needed permission"
  ) {
    withClient(garage) { client =>
      for {
        none      <- client.get("/garage/vehicles/WVW1")
        invalid   <- client.get("/garage/vehicles/WVW1", "Authorization" -> "Bearer forged")
        offline   <- client.get("/garage/vehicles/WVW1", "Authorization" -> "Bearer offline")
        forbidden <- client.delete("/garage/vehicles/WVW1", mechanic)
        allowed   <- client.delete("/garage/vehicles/WVW1", foreman)
      } yield {
        assertEquals(
          (none.status, invalid.status, offline.status, forbidden.status, allowed.status),
          (Status.Unauthorized, Status.Unauthorized, Status.ServiceUnavailable, Status.Forbidden, Status.NoContent)
        )
        assert(offline.body.contains("\"code\":\"coilix.web.authentication.unavailable\""), offline.body)
        assert(forbidden.body.contains("\"code\":\"coilix.web.forbidden\""), forbidden.body)
      }
    }
  }

  test("authenticates the credentials that the reader of the application reads, and refuses another scheme") {
    withClient(garage) { client =>
      for {
        key   <- client.get("/garage/vehicles/WVW1", "X-Garage-Key" -> "bay-1")
        basic <- client.get("/garage/vehicles/WVW1", "Authorization" -> "Basic YW5uOnNlY3JldA==")
        empty <- client.get("/garage/vehicles/WVW1", "Authorization" -> "Bearer ")
      } yield {
        assertEquals((key.status, key.body), (Status.Ok, "WVW1 for bay 1"))
        assertEquals((basic.status, empty.status), (Status.Unauthorized, Status.Unauthorized))
      }
    }
  }

  test("passes the user made by the principal mapper from the request, once per request, or its refusal") {
    garage.withIORuntime(munitIORuntime).useIO(client.flatMap { client =>
      for {
        before    <- IO(bean[Technicians].calls).flatMap(_.get)
        senior    <- client.get("/garage/me", foreman, "X-Bay" -> "2")
        after     <- IO(bean[Technicians].calls).flatMap(_.get)
        closed    <- client.get("/garage/me", foreman, "X-Bay" -> "13")
        anonymous <- client.get("/garage/me")
        guest     <- client.get("/garage/greeting")
        mechanic  <- client.get("/garage/greeting", mechanic)
      } yield {
        assertEquals((senior.status, senior.body, after - before), (Status.Ok, "foreman senior true at 2 same true", 1))
        assertEquals(closed.status, Status.Forbidden)
        assert(closed.body.contains("\"code\":\"garage.bay.closed\""), closed.body)
        assertEquals(anonymous.status, Status.Unauthorized)
        assertEquals((guest.body, mechanic.body), ("hello guest", "hello mechanic"))
      }
    })
  }

  test("decides the access rule on the user the endpoint takes, with its grants beyond its roles") {
    withClient(garage) { client =>
      for {
        lead      <- client.delete("/garage/bays/7/vehicles/WVW1", mechanic, "X-Bay" -> "7")
        other     <- client.delete("/garage/bays/2/vehicles/WVW1", mechanic, "X-Bay" -> "2")
        boss      <- client.delete("/garage/bays/2/vehicles/WVW1", foreman)
        closed    <- client.delete("/garage/bays/13/vehicles/WVW1", foreman, "X-Bay" -> "13")
        anonymous <- client.delete("/garage/bays/7/vehicles/WVW1")
      } yield {
        assertEquals((lead.status, lead.body), (Status.Ok, "WVW1 towed from bay 7 by mechanic"))
        assertEquals(
          (other.status, boss.status, closed.status, anonymous.status),
          (Status.Forbidden, Status.Ok, Status.Forbidden, Status.Unauthorized)
        )
      }
    }
  }

  test("stops the startup when an endpoint takes a type of the application without its principal mapper") {
    val unmapped = CoilixTestSetup.forPackages("dev.coilix.web.unmapped").withProperties(
      "coilix.web.enabled"            -> "false",
      "coilix.web.management.enabled" -> "false"
    )
    unmapped.withIORuntime(munitIORuntime).useIO(IO.unit).attempt.map { result =>
      assert(
        result.left.exists(messagesOf(_).exists(_.contains("GET /badges/mine needs a bean of"))),
        result.toString
      )
    }
  }

  test("passes the principal to the endpoint and writes the headers of its response") {
    withClient(garage)(_.get("/garage/vehicles/WVW1", mechanic)).map { response =>
      assertEquals((response.status, response.body, response.header("x-vehicle")), (Status.Ok, "WVW1 for mechanic", Some("WVW1")))
    }
  }

  test("answers errors with the converter of the endpoint before the one of its trait") {
    withClient(garage) { client =>
      for {
        unknown <- client.get("/garage/vehicles/XYZ", mechanic)
        locked  <- client.put("/garage/vehicles/LOCK/lock", "", mechanic)
        free    <- client.put("/garage/vehicles/FREE/lock", "", mechanic)
      } yield {
        assertEquals((unknown.status, locked.status, free.status), (Status.NotFound, Status(423), Status.NoContent))
        assert(unknown.body.contains("\"arguments\":{\"vin\":\"XYZ\"}"), unknown.body)
      }
    }
  }

  test("answers an error that knows its problem, and a header parameter") {
    withClient(garage) { client =>
      for {
        full   <- client.post("/garage/bays/3/vehicles", "", mechanic, "X-Driver" -> "ann")
        parked <- client.post("/garage/bays/1/vehicles", "", mechanic, "X-Driver" -> "ann")
        nobody <- client.post("/garage/bays/1/vehicles", "", mechanic)
      } yield {
        assertEquals(
          (full.status, parked.status, parked.body, nobody.status),
          (Status.Conflict, Status.Created, "parked by ann", Status.BadRequest)
        )
      }
    }
  }

  test("answers an error that nothing converts with 500 and its errorId, without details") {
    withClient(garage)(_.get("/garage/vehicles/LOST", mechanic)).map { response =>
      assertEquals(response.status, Status.InternalServerError)
      assert(response.header("x-request-id").exists(id => response.body.contains(s"\"errorId\":\"$id\"")), response.body)
    }
  }

  test("answers a failure with 500 and shows its details only when the settings allow it") {
    withClient(garage)(_.get("/garage/broken")).flatMap { hidden =>
      withClient(garage.withProperties("coilix.web.errors.include-details" -> "true"))(_.get("/garage/broken")).map { shown =>
        assert(!hidden.body.contains("jammed"), hidden.body)
        assert(shown.body.contains("java.lang.IllegalStateException: the lift is jammed"), shown.body)
      }
    }
  }

  test("validates a body with @Valid and answers violations with 400") {
    withClient(garage) { client =>
      for {
        valid   <- client.post("/garage/inspections", "brakes ok", mechanic)
        invalid <- client.post("/garage/inspections", "  ", mechanic)
      } yield {
        assertEquals((valid.status, valid.body, invalid.status), (Status.Created, "brakes ok", Status.BadRequest))
        assert(invalid.body.contains("\"violations\":[{"), invalid.body)
        assert(invalid.body.contains("\"path\":\"note\""), invalid.body)
      }
    }
  }

  test("answers an unknown path with 404 and a wrong method with 405 and the allowed ones") {
    withClient(garage) { client =>
      for {
        missing <- client.get("/garage/nowhere")
        wrong   <- client.delete("/garage/hours")
      } yield {
        assertEquals((missing.status, wrong.status, wrong.header("allow")), (Status.NotFound, Status.MethodNotAllowed, Some("GET")))
      }
    }
  }

  test("runs the filters in their order, only where they apply, and keeps the request id of the caller") {
    withClient(garage) { client =>
      for {
        bay   <- client.get("/garage/bays/1", "X-Request-Id" -> "req-42")
        hours <- client.get("/garage/hours", "traceparent" -> "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01")
      } yield {
        assertEquals((bay.header("x-stamp"), bay.header("x-request-id")), (Some("trace,stamp"), Some("req-42")))
        assertEquals(
          (hours.header("x-stamp"), hours.header("x-request-id")),
          (Some("stamp"), Some("4bf92f3577b34da6a3ce929d0e0e4736"))
        )
      }
    }
  }

  test("gives a request without an identifier a new request id of 22 characters") {
    withClient(garage) { client =>
      client.get("/garage/hours").map(hours => assertEquals(hours.header("x-request-id").map(_.length), Some(22)))
    }
  }

  test("answers a CORS preflight and marks responses only for allowed origins") {
    withClient(garage.withProperties("coilix.web.cors.allowed-origins" -> "https://fleet.example.com")) { client =>
      for {
        preflight <- client.send(
                       HttpMethod.Options,
                       "/garage/hours",
                       "",
                       "Origin"                        -> "https://fleet.example.com",
                       "Access-Control-Request-Method" -> "GET"
                     )
        allowed   <- client.get("/garage/hours", "Origin" -> "https://fleet.example.com")
        other     <- client.get("/garage/hours", "Origin" -> "https://evil.example.com")
      } yield {
        assertEquals(preflight.status, Status.NoContent)
        assertEquals(allowed.header("access-control-allow-origin"), Some("https://fleet.example.com"))
        assertEquals(other.header("access-control-allow-origin"), None)
      }
    }
  }

  test("does not serve disabled endpoints") {
    withClient(garage.withProperties("coilix.web.disabled-endpoints" -> "GarageApi.hours"))(_.get("/garage/hours")).map(response =>
      assertEquals(response.status, Status.NotFound)
    )
  }

  test("stops the startup when two controllers serve the same route or a controller serves no endpoint trait") {
    val twins = CoilixTestSetup.forPackages("dev.coilix.web.twins").withProperties(
      "coilix.web.enabled"            -> "false",
      "coilix.web.management.enabled" -> "false"
    )
    val bare  = CoilixTestSetup.forPackages("dev.coilix.web.bare").withProperties(
      "coilix.web.enabled"            -> "false",
      "coilix.web.management.enabled" -> "false"
    )
    for {
      repeated <- twins.withIORuntime(munitIORuntime).useIO(IO.unit).attempt
      empty    <- bare.withIORuntime(munitIORuntime).useIO(IO.unit).attempt
    } yield {
      assert(
        repeated.left.exists(messagesOf(_).exists(_.contains("Several controllers serve the same route: GET /twins"))),
        repeated.toString
      )
      assert(empty.left.exists(messagesOf(_).exists(_.contains("implements no trait with @HttpApi"))), empty.toString)
    }
  }

  private def messagesOf(error: Throwable): List[String] =
    List.unfold(Option(error))(_.map(current => (String.valueOf(current.getMessage), Option(current.getCause))))
}
