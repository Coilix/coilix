package dev.coilix.demo

import cats.effect.IO
import cats.effect.Ref
import dev.coilix.config.valuetype.Secret
import dev.coilix.keycloak.admin.AdminClientSettings
import dev.coilix.keycloak.admin.HttpKeycloakAdminClient
import dev.coilix.keycloak.admin.KeycloakAdminClients
import dev.coilix.keycloak.admin.RefreshingAdminTokens
import org.http4s.HttpApp
import org.http4s.Request
import org.http4s.Response
import org.http4s.Status
import org.http4s.Uri
import org.http4s.client.Client
import org.http4s.headers.Location

/** A Keycloak in memory that answers the calls of the staff onboarding and records them. */
final case class NorthsideKeycloak(calls: Ref[IO, List[String]]) {

  private val base = Uri.unsafeFromString("http://login.northside.test")

  def clients: IO[KeycloakAdminClients] = {
    val http     = Client.fromHttpApp(HttpApp[IO](answer))
    val settings = AdminClientSettings(base.renderString, clientId = "workshop-admin", clientSecret = Some(Secret("demo")))
    IO.fromEither(settings.grant.left.map(IllegalArgumentException(_)))
      .flatMap(RefreshingAdminTokens.of("northside", base, settings, _, http))
      .map(tokens => KeycloakAdminClients(Map("northside" -> HttpKeycloakAdminClient("northside", base, http, tokens))))
  }

  private def answer(request: Request[IO]): IO[Response[IO]] = {
    val path = request.uri.path.renderString
    calls.update(_ :+ s"${request.method.name} $path") *>
      (path match {
        case p if p.endsWith("/token")                                                                                => text("""{"access_token":"t1","expires_in":300}""")
        case "/admin/realms/northside/users" if request.method.name == "GET"                                          =>
          text("""[{"id":"u-42","username":"ola"}]""")
        case "/admin/realms/northside/users"                                                                          =>
          IO.pure(Response[IO](Status.Created).putHeaders(Location(base / "admin" / "realms" / "northside" / "users" / "u-42")))
        case "/admin/realms/northside/users/u-42/sessions"                                                            => text("""[{"id":"s1","username":"ola","userId":"u-42"}]""")
        case "/admin/realms/northside/roles/mechanic"                                                                 => text("""{"id":"r-mech","name":"mechanic"}""")
        case "/admin/realms/northside/group-by-path/staff/mechanic"                                                   =>
          text("""{"id":"g-mech","name":"mechanic","path":"/staff/mechanic"}""")
        case "/admin/realms/northside/authentication/required-actions/CONFIGURE_TOTP" if request.method.name == "GET" =>
          text("""{"alias":"CONFIGURE_TOTP","name":"Configure OTP","enabled":true,"defaultAction":false,"priority":10}""")
        case "/admin/realms/northside/clients"                                                                        =>
          text("""[{"id":"c-board","clientId":"workshop-board"}]""")
        case "/admin/realms/northside/clients/c-board/client-secret"                                                  =>
          text("""{"type":"secret","value":"board-secret-2"}""")
        case "/admin/realms/northside/groups/g-mech/members"                                                          =>
          text("""[{"id":"u-2","username":"piotr"},{"id":"u-1","username":"anna"}]""")
        case "/admin/realms/northside/clients/c-board/authz/resource-server/resource/search"                          =>
          text("""{"_id":"res-cards","name":"job-card","scopes":[{"id":"sc-close","name":"close"}]}""")
        case "/admin/realms/northside/clients/c-board/authz/resource-server/policy/evaluate"                          =>
          text("""{"results":[],"entitlements":false,"status":"PERMIT"}""")
        case "/admin/realms/northside/organizations"                                                                  =>
          IO.pure(Response[IO](Status.Created).putHeaders(Location(base / "admin" / "realms" / "northside" / "organizations" /
            "o-baltic")))
        case "/admin/realms/northside/workflows"                                                                      =>
          IO.pure(Response[IO](Status.Created).putHeaders(Location(base / "admin" / "realms" / "northside" / "workflows" /
            "w-dormant")))
        case "/admin/realms/northside/organizations/o-baltic/members"                                                 =>
          text("""[{"id":"u-7","username":"marta","membershipType":"MANAGED"}]""")
        case _                                                                                                        => IO.pure(Response[IO](Status.NoContent))
      })
  }

  private def text(body: String): IO[Response[IO]] = IO.pure(Response[IO](Status.Ok).withEntity(body))
}
