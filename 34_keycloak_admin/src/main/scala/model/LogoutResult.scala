package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/** The clients Keycloak told and failed to tell about a logout of all sessions (`GlobalRequestResult`). */
case class LogoutResult(successRequests: List[String] = Nil, failedRequests: List[String] = Nil) derives DecoderObject
