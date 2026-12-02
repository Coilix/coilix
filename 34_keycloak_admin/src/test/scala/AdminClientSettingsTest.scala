package dev.coilix.keycloak.admin

import dev.coilix.config.valuetype.Secret
import munit.FunSuite

final class AdminClientSettingsTest extends FunSuite {

  private val base = AdminClientSettings("https://login.example.com")

  test("chooses the client credentials grant for a secret without a user") {
    assertEquals(base.copy(clientSecret = Some(Secret("s"))).grant, Right(AdminGrant.ClientCredentials("admin-cli", Secret("s"))))
  }

  test("chooses the password grant for a user, with the secret of a confidential client") {
    assertEquals(
      base.copy(username = Some("admin"), password = Some(Secret("p")), clientSecret = Some(Secret("s"))).grant,
      Right(AdminGrant.Password("admin-cli", "admin", Secret("p"), Some(Secret("s"))))
    )
  }

  test("says what is missing for a grant") {
    assertEquals(base.grant, Left("neither client-secret nor username and password are set"))
    assertEquals(base.copy(username = Some("admin")).grant, Left("username is set without password"))
    assertEquals(base.copy(password = Some(Secret("p"))).grant, Left("password is set without username"))
  }

  test("sends the client secret with a refresh and never shows it") {
    val grant = AdminGrant.ClientCredentials("provisioner", Secret("s3cret"))
    assertEquals(
      grant.refreshForm("r"),
      List("grant_type" -> "refresh_token", "client_id" -> "provisioner", "refresh_token" -> "r", "client_secret" -> "s3cret")
    )
    assertEquals(grant.toString.contains("s3cret"), false)
  }
}
