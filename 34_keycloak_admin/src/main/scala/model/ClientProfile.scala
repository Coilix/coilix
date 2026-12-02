package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/** A client profile: the executors that check and change the clients of a client policy (`ClientProfileRepresentation`). */
case class ClientProfile(
  name:        String,
  description: Option[String]             = None,
  executors:   List[ClientPolicyExecutor] = Nil
) derives JsonObject
