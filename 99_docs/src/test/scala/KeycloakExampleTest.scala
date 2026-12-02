package com.example

import dev.coilix.config.ConfigError.orThrow
import dev.coilix.config.Environment
import dev.coilix.config.TypesafeConfigTree
import dev.coilix.config.YamlConfigFormat
import dev.coilix.keycloak.KeycloakRealm
import dev.coilix.keycloak.KeycloakSettings
import java.nio.file.Paths

class KeycloakExampleTest extends munit.FunSuite {

  private val resources = Paths.get(sys.props.getOrElse("coilix.docs.resources", "99_docs/examples/next/resources"))

  test("the guide configuration allows the staff and partner realms and introspects the lightweight tokens of partners") {
    val url    = resources.resolve("guides/keycloak/application.yaml").toUri.toURL
    val realms = KeycloakSettings.from(Environment.of(TypesafeConfigTree(YamlConfigFormat().parse(url).orThrow))).allowedRealms
    assertEquals(
      realms.map(realm => realm.introspection.map(endpoint => (realm.name, endpoint.uri, endpoint.clientId))),
      List(
        Some(("partners", "https://login.example.com/realms/partners/protocol/openid-connect/token/introspect", "orders-api")),
        None
      )
    )
    assertEquals(
      realms.map(_.copy(introspection = None)),
      List(
        KeycloakRealm(
          "partners",
          "https://login.example.com/realms/partners",
          "https://login.example.com/realms/partners/protocol/openid-connect/certs",
          Some("orders-api")
        ),
        KeycloakRealm(
          "staff",
          "https://login.example.com/realms/staff",
          "https://login.example.com/realms/staff/protocol/openid-connect/certs",
          None
        )
      )
    )
  }
}
