package dev.coilix.keycloak.admin

import cats.effect.IO
import dev.coilix.config.valuetype.Secret
import dev.coilix.context.CoilixModules
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixIOTestSetup.*
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class KeycloakAdminModuleTest extends CatsEffectSuite with CoilixIOSuite {

  private def setup(properties: (String, String)*): CoilixTestSetup =
    CoilixTestSetup.forPackages("dev.coilix.keycloak.admin.none").withProperties(properties*).withIORuntime(munitIORuntime)

  test("binds a client for each entry of coilix.keycloak.admin.clients") {
    setup(
      "coilix.keycloak.admin.clients.main.url"             -> "https://login.example.com",
      "coilix.keycloak.admin.clients.main.client-id"       -> "provisioner",
      "coilix.keycloak.admin.clients.main.client-secret"   -> "s3cret",
      "coilix.keycloak.admin.clients.main.request-timeout" -> "5s",
      "coilix.keycloak.admin.clients.ops.url"              -> "https://ops.example.com/",
      "coilix.keycloak.admin.clients.ops.username"         -> "admin",
      "coilix.keycloak.admin.clients.ops.password"         -> "pw"
    ).useIO {
      IO {
        val settings = bean[KeycloakAdminSettings].clients
        assertEquals(bean[KeycloakAdminClients].names, List("main", "ops"))
        assertEquals(settings("main").grant, Right(AdminGrant.ClientCredentials("provisioner", Secret("s3cret"))))
        assertEquals((settings("main").realm, settings("main").requestTimeout), ("master", 5.seconds))
        assertEquals(bean[KeycloakAdminClients].client("ops").name, "ops")
      }
    }
  }

  test("stops the start for a client without a grant") {
    setup("coilix.keycloak.admin.clients.main.url" -> "https://login.example.com").useIO(IO.unit).attempt.map { result =>
      assert(result.left.exists(rootMessage(_).contains("Keycloak admin client main")), result.toString)
    }
  }

  test("names the missing client and the defined ones") {
    setup().useIO(IO(bean[KeycloakAdminClients].client("main")).attempt).map { result =>
      assertEquals(
        result.left.map(_.getMessage),
        Left("No Keycloak admin client main in coilix.keycloak.admin.clients; defined: none")
      )
    }
  }

  test("stops the start for a client whose url is not an address") {
    setup(
      "coilix.keycloak.admin.clients.main.url"           -> "http://bad host",
      "coilix.keycloak.admin.clients.main.client-secret" -> "s"
    ).useIO(IO.unit).attempt.map(result =>
      assert(result.left.exists(rootMessage(_).contains("is not an address")), result.toString)
    )
  }

  test("gives the client named default and lists the defined clients when one is missing") {
    setup(
      "coilix.keycloak.admin.clients.default.url"           -> "https://login.example.com",
      "coilix.keycloak.admin.clients.default.client-secret" -> "s",
      "coilix.keycloak.admin.clients.ops.url"               -> "https://ops.example.com",
      "coilix.keycloak.admin.clients.ops.client-secret"     -> "s"
    ).useIO(IO((bean[KeycloakAdminClients].default.name, IO(bean[KeycloakAdminClients].client("main")))).flatMap((name, missing) =>
      missing.attempt.map(name -> _)
    ))
      .map { (name, missing) =>
        assertEquals(name, "default")
        assertEquals(
          missing.left.map(_.getMessage),
          Left("No Keycloak admin client main in coilix.keycloak.admin.clients; defined: default, ops")
        )
      }
  }

  test("names the module keycloak-admin") {
    assertEquals(CoilixModules.keyOf(KeycloakAdminModule), Some("keycloak-admin"))
  }

  private def rootMessage(failure: Throwable): String =
    LazyList
      .unfold(Option(failure))(_.map(error => error -> Option(error.getCause)))
      .map(error => Option(error.getMessage).getOrElse(""))
      .mkString(" | ")
}
