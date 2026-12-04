package dev.coilix.common
package registry

import scala.reflect.ClassTag

/**
 * A bean that leaves elements out of the registries whose elements are of type `E`, such as a bean that exists only in one
 * profile and removes the features it does not support. It applies to every element that is an `E`, in every registry,
 * before the keys are checked.
 *
 * ```scala
 * @Component
 * @Profile("eu")
 * case class NoUsCommands() extends RegistryFilter[CommandSettings[?, ?]] {
 *   override def accepts(key: String, element: CommandSettings[?, ?]): Boolean = !key.startsWith("us")
 * }
 * ```
 */
trait RegistryFilter[E](using val elementType: ClassTag[E]) {

  /** Whether the element with the key stays in the registry. */
  def accepts(key: String, element: E): Boolean
}
