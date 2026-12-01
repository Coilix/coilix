package dev.coilix.json
package fleet

case class Part(name: String, parts: List[Part]) derives JsonObject
