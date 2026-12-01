package dev.coilix.cache

/** Why a value left a cache, as told to the `onRemoval` listener of [[dev.coilix.cache.CacheOptions]]. */
enum CacheRemoval {

  /** `invalidate` or `invalidateAll` removed it. */
  case Explicit

  /** A new value for the same key replaced it. */
  case Replaced

  /** Its time to live passed. */
  case Expired

  /** The cache was full. */
  case Size

  /** The garbage collector took it. */
  case Collected
}
