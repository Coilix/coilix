package dev.coilix.cache

import scala.util.control.NoStackTrace

/**
 * Carries a `Left` of an `EitherT` method out of the load of a cache, so the cache keeps nothing and every caller waiting for
 * the same key gets the `Left`.
 *
 * @param error
 *   the left value
 */
final class UncachedLeft(val error: Any) extends RuntimeException("The result is a Left and is not cached") with NoStackTrace
