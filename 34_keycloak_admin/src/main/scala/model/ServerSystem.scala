package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/** The version and environment of the Keycloak server. */
case class ServerSystem(
  version:      String,
  serverTime:   Option[String] = None,
  uptime:       Option[String] = None,
  uptimeMillis: Option[Long]   = None,
  javaVersion:  Option[String] = None,
  javaVendor:   Option[String] = None,
  osName:       Option[String] = None,
  osVersion:    Option[String] = None
) derives DecoderObject
