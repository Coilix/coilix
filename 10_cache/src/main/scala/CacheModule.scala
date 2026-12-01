package dev.coilix.cache

import dev.coilix.context.CoilixModule

/** Adds the beans of [[dev.coilix.cache.CacheConfiguration]]; switched off with `coilix.modules.cache.enabled = false`. */
final class CacheModule extends CoilixModule {

  override def name: String = "cache"

  override def components: List[Class[?]] = List(classOf[CacheConfiguration])
}
