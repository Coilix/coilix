package dev.coilix.cache

/** What a cached method does with its cache. */
enum CacheAction {

  /** Keeps the result of the method under its key, from [[dev.coilix.annotation.Cacheable]]. */
  case Keep

  /**
   * Removes the entry of the key after the method succeeds, from [[dev.coilix.annotation.CacheEvict]].
   *
   * @param allEntries
   *   whether every entry is removed instead
   */
  case Evict(allEntries: Boolean)
}
