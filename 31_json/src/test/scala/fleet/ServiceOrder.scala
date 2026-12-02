package dev.coilix.json
package fleet

case class ServiceOrder(services: List[Service]) derives JsonObject
