package dev.coilix.cache

import dev.coilix.common.ResourceIO

/**
 * Creates the named caches of an application with their settings from `coilix.caches.<name>`; the bean `caches`.
 *
 * ```scala
 * @Configuration
 * class TokenConfiguration {
 *   @Bean
 *   def tokenCache(caches: Caches): ResourceIO[Cache[String, Token]] =
 *     caches.resource[String, Token]("tokens", CacheOptions(timeToLive = token => Some(token.expiresIn)))
 * }
 * ```
 */
trait Caches {

  /** The settings of every named cache. */
  def settings: CachesSettings

  /** A new cache named `name` with its settings, released with the resource. */
  def resource[K, V](name: String, options: CacheOptions[K, V] = CacheOptions[K, V]()): ResourceIO[Cache[K, V]]
}

/** Creates the default [[dev.coilix.cache.Caches]]. */
object Caches {

  /** Caches on Caffeine with `settings`. */
  def default(settings: CachesSettings, registry: CacheRegistry = CacheRegistry()): Caches = CaffeineCaches(settings, registry)
}
