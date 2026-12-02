package com.example

import dev.coilix.config.ConfigError.orThrow
import dev.coilix.config.Environment
import dev.coilix.config.TypesafeConfigTree
import dev.coilix.config.YamlConfigFormat
import dev.coilix.config.valuetype.Secret
import dev.coilix.keycloak.admin.AdminGrant
import dev.coilix.keycloak.admin.KeycloakAdminSettings
import java.nio.file.Paths
import scala.concurrent.duration.DurationInt

class KeycloakAdminExampleTest extends munit.FunSuite {

  private val resources = Paths.get(sys.props.getOrElse("coilix.docs.resources", "99_docs/examples/next/resources"))

  test("the guide configuration defines a client with the client credentials grant") {
    val url    = resources.resolve("guides/keycloak-admin/application.yaml").toUri.toURL
    val config = YamlConfigFormat().parse(url).orThrow
    val main   =
      KeycloakAdminSettings.from(
        Environment.of(TypesafeConfigTree(config))
      ).clients("main")
    assertEquals((main.realm, main.requestTimeout), ("staff", 15.seconds))
    assertEquals(main.grant, Right(AdminGrant.ClientCredentials("provisioner", Secret("provisioner-secret"))))
  }
}
