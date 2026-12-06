package dev.coilix.keycloak

import dev.coilix.config.Environment
import scala.concurrent.duration.DurationInt
import scala.concurrent.duration.FiniteDuration

/**
 * The settings of the keycloak module under `coilix.keycloak`.
 *
 * @param realms
 *   the realms whose tokens are accepted, by name; a token of any other issuer is refused without asking Keycloak
 * @param clockSkew
 *   how far the clocks of Keycloak and of the application may differ when `exp` and `nbf` are checked
 * @param algorithms
 *   the signature algorithms a token may use
 * @param keysRefreshInterval
 *   the shortest time between two reloads of the keys of a realm caused by a token with an unknown key id, so that made-up
 *   key ids cannot flood Keycloak
 * @param requestTimeout
 *   how long a request for the keys of a realm may take
 * @param clientId
 *   the client of the application, whose client roles join the realm roles in the roles of the principal
 */
case class KeycloakSettings(
  realms:              Map[String, KeycloakRealmSettings] = Map.empty,
  clockSkew:           FiniteDuration                     = 30.seconds,
  algorithms:          List[JwsAlgorithm]                 = List(JwsAlgorithm.Rs256),
  keysRefreshInterval: FiniteDuration                     = 10.seconds,
  requestTimeout:      FiniteDuration                     = 10.seconds,
  clientId:            Option[String]                     = None
) {

  /** The allowed realms with their addresses resolved. */
  def allowedRealms: List[KeycloakRealm] =
    realms.toList.sortBy(_._1).map { case (name, settings) => KeycloakRealm(name, settings) }
}

/** Reads [[dev.coilix.keycloak.KeycloakSettings]] from the configuration. */
object KeycloakSettings {

  /** The section of the settings, `coilix.keycloak`. */
  val path: String = "coilix.keycloak"

  /** The settings in `environment`, or the defaults without any realm. */
  def from(environment: Environment): KeycloakSettings =
    environment.get[KeycloakSettings](path).getOrElse(KeycloakSettings())
}
