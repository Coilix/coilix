package dev.coilix.cache

import dev.coilix.common.ResourceIO

/**
 * The default [[dev.coilix.cache.Caches]]: each cache is a [[dev.coilix.cache.CaffeineCache]], and a name missing from the
 * configuration gets the default [[dev.coilix.cache.CacheSettings]].
 *
 * @param settings
 *   the settings of the named caches
 */
case class CaffeineCaches(settings: CachesSettings, registry: CacheRegistry) extends Caches {

  override def resource[K, V](name: String, options: CacheOptions[K, V]): ResourceIO[Cache[K, V]] =
    CaffeineCache.resource(name, settings.of(name), options, registry)
}
