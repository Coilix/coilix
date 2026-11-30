package dev.coilix.security

import dev.coilix.config.Environment

/**
 * The settings under `coilix.security`.
 *
 * ```yaml
 * coilix.security:
 *   client-id: fleet-app
 * ```
 *
 * @param clientId
 *   the client of this application in the identity provider, whose roles count as [[dev.coilix.security.RoleSource.Client]]
 *   roles; without it only realm roles count
 */
case class SecuritySettings(clientId: Option[String] = None)

/** Reads the security settings. */
object SecuritySettings {

  /** The section of the settings. */
  val path: String = "coilix.security"

  /** Reads `coilix.security`. */
  def from(environment: Environment): SecuritySettings =
    SecuritySettings(clientId = environment.get[String](s"$path.client-id"))
}
