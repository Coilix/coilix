package dev.coilix.json
package fleet

case class Workshop(name: String, bays: Int = 2, tags: List[String] = Nil, phone: Option[String] = Some("none")) derives JsonObject
