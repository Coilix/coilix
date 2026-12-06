package com.example
package keycloak

import dev.coilix.keycloak.JwksSource
import dev.coilix.keycloak.KeycloakTestRealm
import dev.coilix.security.Authenticator
import dev.coilix.security.BearerToken
import dev.coilix.security.Credentials
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixIOTestSetup.*
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite

class StaffClaimsTest extends CatsEffectSuite with CoilixIOSuite {
  private val issuer = "https://login.example.com/realms/staff"

  test("reads the roles and the department of a staff member from a token") {
    KeycloakTestRealm.generate("staff", issuer).flatMap { staff =>
      CoilixTestSetup
        .forPackages("com.example.keycloak")
        .withProperties("coilix.keycloak.realms.staff.issuer" -> issuer)
        .replaceBean[JwksSource](KeycloakTestRealm.keys(staff))
        .withIORuntime(munitIORuntime)
        .useIO {
          staff.token("user-7", "ann", realmRoles = Set("clerk"), claims = Map("department" -> "parts")).flatMap { token =>
            bean[Authenticator].authenticate(BearerToken(token)).value.map { principal =>
              assertEquals(principal.map(p => (p.roles, p.attributes.get("department"))), Right((Set("clerk"), Some("parts"))))
            }
          }
        }
    }
  }
}
