package dev.coilix.cache

import dev.coilix.annotation.Registered
import dev.coilix.context.CoilixModule
import dev.coilix.context.DefinitionProcessor

/**
 * Adds the beans of [[dev.coilix.cache.CacheConfiguration]] and the [[dev.coilix.cache.CacheDefinitionProcessor]] of
 * `@Cacheable` and `@CacheEvict` methods; switched off with `coilix.modules.cache.enabled = false`.
 */
@Registered
object CacheModule extends CoilixModule {

  override def components: List[Class[?]] = List(classOf[CacheConfiguration])

  override def definitionProcessors: List[DefinitionProcessor] = List(CacheDefinitionProcessor())
}
