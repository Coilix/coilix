package dev.coilix.json
package fleet

case class Owner(name: String, phone: Option[String]) derives JsonObject
