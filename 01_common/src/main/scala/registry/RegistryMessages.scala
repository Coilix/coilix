package dev.coilix.common
package registry

import dev.coilix.annotation.Registered
import dev.coilix.common.i18n.MessageCatalog
import dev.coilix.common.i18n.MessageTemplate

/** The messages of registries, with keys under `coilix.registry`. */
@Registered
object RegistryMessages extends MessageCatalog("coilix.registry") {

  /** The message of [[dev.coilix.common.registry.RegistryError.DuplicateKey]]. */
  val duplicateKey: MessageTemplate[RegistryError.DuplicateKey] =
    MessageTemplate[RegistryError.DuplicateKey]("Registry %s has more than one element with the key %s: %s")(
      _.registry,
      _.key,
      _.elements.mkString(", ")
    )

  /** The message of [[dev.coilix.common.registry.RegistryError.InvalidKey]]. */
  val invalidKey: MessageTemplate[RegistryError.InvalidKey] =
    MessageTemplate[RegistryError.InvalidKey]("Registry %s does not accept the key %s of %s, which must match %s")(
      _.registry,
      _.key,
      _.element,
      _.pattern
    )

  /** The message of [[dev.coilix.common.registry.RegistryError.MissingKey]]. */
  val missingKey: MessageTemplate[RegistryError.MissingKey] =
    MessageTemplate[RegistryError.MissingKey]("Registry %s has no element with the key %s")(_.registry, _.key)
}
