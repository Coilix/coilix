package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/** The settings of a required action, such as how often it is asked for (`RequiredActionConfigRepresentation`). */
case class RequiredActionConfig(config: Map[String, String] = Map.empty) derives JsonObject
