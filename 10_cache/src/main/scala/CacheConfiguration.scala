package dev.coilix.cache

import dev.coilix.annotation.Bean
import dev.coilix.annotation.Configuration
import dev.coilix.common.ResourceIO
import dev.coilix.config.Environment

/**
 * The beans of the cache module: `cachesSettings` from `coilix.caches`, `caches`, which creates the named caches, and
 * `namedCaches`, which keeps the caches of annotated methods.
 */
@Configuration
final class CacheConfiguration {

  /** The settings of the named caches. */
  @Bean
  def cachesSettings(environment: Option[Environment]): CachesSettings =
    environment.fold(CachesSettings())(CachesSettings.from)

  /** Creates the named caches. */
  @Bean
  def caches(settings: CachesSettings): Caches = Caches.default(settings)

  /** The caches of `@Cacheable` and `@CacheEvict` methods, closed with the context. */
  @Bean
  def namedCaches(caches: Caches): ResourceIO[NamedCaches] = NamedCaches.resource(caches)
}
