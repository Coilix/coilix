package com.example
package keycloak

import dev.coilix.annotation.Component
import dev.coilix.keycloak.ClaimsMapper
import dev.coilix.keycloak.KeycloakClaimsMapper
import dev.coilix.keycloak.VerifiedToken
import dev.coilix.security.AuthenticationError
import dev.coilix.security.Principal

@Component
final class StaffClaims extends ClaimsMapper {
  private val keycloak = KeycloakClaimsMapper()

  override def principal(token: VerifiedToken): Either[AuthenticationError, Principal] =
    keycloak.principal(token).map { principal =>
      Option(token.claims.getStringClaim("department")).fold(principal) { department =>
        principal.copy(attributes = principal.attributes + ("department" -> department))
      }
    }
}
