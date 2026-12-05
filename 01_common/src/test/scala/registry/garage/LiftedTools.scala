package dev.coilix.common
package registry
package garage

import dev.coilix.common.i18n.Message

object LiftedTools extends Registry[Tool](KeyBuilder.lowerCamel) {

  override protected def check(entries: List[RegistryEntry[Tool]], context: RegistryContext): List[RegistryError] =
    context.property("garage.lift-capacity").map(_.toInt).fold(List.empty[RegistryError])(capacity =>
      entries.filter(_.element.weight > capacity).map(entry => RegistryError.RejectedElement(name, entry.key, tooHeavy(entry.key)))
    )

  private def tooHeavy(key: String): Message = Message("garage.too.heavy", s"The lift cannot hold $key")
}
