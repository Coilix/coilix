package dev.coilix.cache

import cats.effect.IO

/**
 * A cache of values by key in memory, with every operation in `IO`.
 *
 * ```scala
 * @Bean
 * def tokenCache(caches: Caches): ResourceIO[Cache[String, Token]] = caches.resource[String, Token]("tokens")
 *
 * def token(id: String): IO[Token] = tokenCache.getOrLoad(id)(issuer.issue(id))
 * ```
 *
 * Entries expire after the time to live of their [[dev.coilix.cache.CacheSettings]] or of the value, and the oldest give way
 * when the cache holds `max-size` of them. Time is read from the clock of cats-effect, so tests can move it with
 * `TestControl`.
 *
 * @tparam K
 *   the type of the keys
 * @tparam V
 *   the type of the values
 */
trait Cache[K, V] {

  /** The name of the cache, which is also its section under `coilix.caches`. */
  def name: String

  /** The value of `key`, or `None` when it is missing, expired or still being loaded. */
  def get(key: K): IO[Option[V]]

  /**
   * The value of `key`, loaded by `load` and kept when it is missing.
   *
   * Concurrent calls for the same missing key run `load` once and all get its result. A failed load keeps nothing, so the
   * next call loads again; when the call that loads is canceled, the waiting calls load again themselves.
   */
  def getOrLoad(key: K)(load: IO[V]): IO[V]

  /** Keeps `value` for `key`, replacing an earlier value. */
  def put(key: K, value: V): IO[Unit]

  /** Removes the value of `key`. */
  def invalidate(key: K): IO[Unit]

  /** Removes every value. */
  def invalidateAll: IO[Unit]

  /** The number of values kept, after removing those that expired. */
  def size: IO[Long]

  /** The hits, misses, loads and evictions so far; all zero when the settings turn statistics off. */
  def statistics: IO[CacheStatistics]
}
