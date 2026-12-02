package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/** The profile of the Keycloak server and its features that are off, in preview or experimental. */
case class ServerProfile(
  name:                 Option[String] = None,
  disabledFeatures:     List[String]   = Nil,
  previewFeatures:      List[String]   = Nil,
  experimentalFeatures: List[String]   = Nil
) derives DecoderObject
