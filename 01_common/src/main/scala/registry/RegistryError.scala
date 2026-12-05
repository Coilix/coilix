package dev.coilix.common
package registry

import dev.coilix.common.i18n.Message
import dev.coilix.common.i18n.Translatable

/** Why a [[dev.coilix.common.registry.Registry]] cannot be loaded or answer. */
enum RegistryError extends Translatable {

  /**
   * Two elements of the registry have the same key.
   *
   * @param registry
   *   the name of the registry
   * @param key
   *   the key
   * @param elements
   *   the classes of the elements with the key
   */
  case DuplicateKey(registry: String, key: String, elements: List[String])

  /**
   * A key does not match the pattern of the registry.
   *
   * @param registry
   *   the name of the registry
   * @param key
   *   the key
   * @param pattern
   *   the pattern of the registry
   * @param element
   *   the class of the element
   */
  case InvalidKey(registry: String, key: String, pattern: String, element: String)

  /**
   * No element of the registry has the key.
   *
   * @param registry
   *   the name of the registry
   * @param key
   *   the key
   */
  case MissingKey(registry: String, key: String)

  /**
   * The registry rejects an element in its own check, such as an element that needs a bean the application lacks.
   *
   * @param registry
   *   the name of the registry
   * @param key
   *   the key of the element
   * @param reason
   *   the message of the registry that says why, shown as the text of the error
   */
  case RejectedElement(registry: String, key: String, reason: Message)

  override def text: Message =
    this match {
      case error: DuplicateKey    => RegistryMessages.duplicateKey(error)
      case error: InvalidKey      => RegistryMessages.invalidKey(error)
      case error: MissingKey      => RegistryMessages.missingKey(error)
      case error: RejectedElement => error.reason
    }
}
