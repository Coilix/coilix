package dev.coilix.cache

import dev.coilix.common.CoilixException

/**
 * A method with [[dev.coilix.annotation.Cacheable]] or [[dev.coilix.annotation.CacheEvict]] that Coilix cannot cache, such as
 * one that does not return `IO` or `EitherT`, or one that no trait of the bean declares.
 *
 * @param message
 *   what is wrong with the method
 */
final class InvalidCachedMethodException(message: String) extends CoilixException(message)
