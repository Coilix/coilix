package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * The settings of an authenticator in a flow, such as the OTP policy of a conditional OTP (`AuthenticatorConfigRepresentation`).
 * A new configuration has no id.
 */
case class AuthenticatorConfig(id: Option[String] = None, alias: String, config: Map[String, String] = Map.empty) derives JsonObject
