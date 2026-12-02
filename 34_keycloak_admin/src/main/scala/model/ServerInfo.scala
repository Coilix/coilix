package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject
import io.circe.Json

/**
 * What the Keycloak server runs and offers (`GET /admin/serverinfo`).
 *
 * @param themes
 *   the themes by kind, such as `login`
 * @param enums
 *   the values of the enumerations of the admin console, such as `sslRequired`
 * @param componentTypes
 *   the implementations of each component kind
 * @param providers
 *   the providers of each SPI, as Keycloak describes them
 */
case class ServerInfo(
  systemInfo:       Option[ServerSystem]             = None,
  memoryInfo:       Option[ServerMemory]             = None,
  profileInfo:      Option[ServerProfile]            = None,
  themes:           Map[String, List[ServerTheme]]   = Map.empty,
  passwordPolicies: List[PasswordPolicyType]         = Nil,
  enums:            Map[String, List[String]]        = Map.empty,
  componentTypes:   Map[String, List[ComponentType]] = Map.empty,
  providers:        Map[String, Json]                = Map.empty
) derives DecoderObject
