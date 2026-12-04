package dev.coilix.common
package registry

/**
 * An element of a [[dev.coilix.common.registry.Registry]] with its key.
 *
 * @param key
 *   the key, unique in the registry
 * @param element
 *   the element
 */
case class RegistryEntry[E](key: String, element: E)
