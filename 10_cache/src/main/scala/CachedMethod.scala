package dev.coilix.cache

/**
 * A method that a cache proxy handles.
 *
 * @param label
 *   the description of the method for messages
 * @param cache
 *   the name of the cache
 * @param key
 *   the positions of the arguments that make the key, empty for all of them
 * @param action
 *   whether the method fills the cache or removes from it
 * @param either
 *   whether the method returns `EitherT[IO, E, A]` instead of `IO[A]`
 */
case class CachedMethod(label: String, cache: String, key: List[Int], action: CacheAction, either: Boolean) {

  /** The key of a call with `arguments`. */
  def keyOf(arguments: List[AnyRef]): List[AnyRef] =
    if (key.isEmpty) arguments else key.map(arguments)
}
