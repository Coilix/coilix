package dev.coilix.keycloak

import cats.effect.IO
import cats.effect.Ref
import dev.coilix.config.valuetype.Secret
import dev.coilix.security.AuthenticationError
import java.net.ConnectException
import munit.CatsEffectSuite
import org.http4s.HttpApp
import org.http4s.Request
import org.http4s.Response
import org.http4s.Status
import org.http4s.client.Client
import org.http4s.headers.Authorization

final class HttpTokenIntrospectorTest extends CatsEffectSuite {

  private val endpoint =
    RealmIntrospection("https://login.example.com/realms/shop/protocol/openid-connect/token/introspect", "orders-api", Secret("s3"))

  private def seenOf(request: Request[IO], form: String): String = {
    val credentials = request.headers.get[Authorization].map(_.credentials.renderString).getOrElse("")
    s"${request.method.name} ${request.uri.renderString} $credentials $form"
  }

  private def answering(status: Status, body: String): IO[(HttpTokenIntrospector, Ref[IO, List[String]])] =
    Ref.of[IO, List[String]](Nil).map { seen =>
      val app = HttpApp[IO] { (request: Request[IO]) =>
        request.bodyText.compile.string.flatMap(form => seen.update(_ :+ seenOf(request, form))) *>
          IO.pure(Response[IO](status).withEntity(body))
      }
      (HttpTokenIntrospector(Client.fromHttpApp(app)), seen)
    }

  test("posts the token with the client credentials and reads the claims of an active token") {
    answering(Status.Ok, """{"active":true,"sub":"user-1","iss":"https://login.example.com/realms/shop"}""").flatMap {
      (introspector, seen) => introspector.introspect(endpoint, "abc.def.ghi").value.product(seen.get)
    }.map { (found, seen) =>
      assertEquals(found.map(_.getSubject), Right("user-1"))
      assertEquals(seen, List(s"POST ${endpoint.uri} Basic b3JkZXJzLWFwaTpzMw== token=abc.def.ghi&token_type_hint=access_token"))
    }
  }

  test("refuses a token Keycloak calls inactive") {
    answering(Status.Ok, """{"active":false}""").flatMap(_._1.introspect(endpoint, "t").value).assertEquals(
      Left(AuthenticationError.InvalidCredentials("the token is not active"))
    )
  }

  test("reports a refused client and an answer that is not JSON as unavailable") {
    for {
      refused <- answering(Status.Unauthorized, """{"error":"invalid_client"}""").flatMap(_._1.introspect(endpoint, "t").value)
      garbled <- answering(Status.Ok, "<html/>").flatMap(_._1.introspect(endpoint, "t").value)
    } yield {
      assertEquals(refused, Left(AuthenticationError.Unavailable("the introspection endpoint answered 401")))
      assertEquals(garbled, Left(AuthenticationError.Unavailable("the introspection endpoint did not answer with JSON")))
    }
  }

  test("reports an endpoint that cannot be reached or is not an address as unavailable") {
    val failing = HttpTokenIntrospector(Client[IO](_ => IO.raiseError(ConnectException("refused")).toResource))
    for {
      unreachable <- failing.introspect(endpoint, "t").value
      malformed   <- failing.introspect(endpoint.copy(uri = "::bad"), "t").value
    } yield {
      assertEquals(unreachable, Left(AuthenticationError.Unavailable("the introspection endpoint cannot be reached: refused")))
      assertEquals(malformed, Left(AuthenticationError.Unavailable("::bad is not an address")))
    }
  }
}
