package dev.coilix.common
package registry

/**
 * Thrown when a [[dev.coilix.common.registry.Registry]] cannot be loaded or has no element with a key, with all its errors.
 *
 * @param errors
 *   the errors, at least one
 */
final class RegistryException(val errors: List[RegistryError]) extends CoilixException(errors.map(_.text.toString).mkString("; "))
