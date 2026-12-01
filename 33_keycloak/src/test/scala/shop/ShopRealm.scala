package dev.coilix.keycloak
package shop

import dev.coilix.annotation.Bean
import dev.coilix.annotation.Configuration
import dev.coilix.keycloak.JwksSource
import dev.coilix.keycloak.KeycloakTestRealm
import java.nio.charset.StandardCharsets

@Configuration
final class ShopRealm {

  @Bean
  def jwksSource(): JwksSource = KeycloakTestRealm.keys(ShopRealm.realm)
}

object ShopRealm {

  val issuer: String = "https://login.example.com/realms/shop"

  val realm: KeycloakTestRealm = KeycloakTestRealm.fromJwk("shop", issuer, signingKey)

  private def signingKey: String = {
    val stream = classOf[ShopRealm].getClassLoader.getResourceAsStream("keycloak/northside-signing-key.json")
    try new String(stream.readAllBytes(), StandardCharsets.UTF_8)
    finally stream.close()
  }
}
