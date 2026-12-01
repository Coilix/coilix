package dev.coilix.cache

import dev.coilix.config.Environment

/**
 * The settings of every named cache, read from `coilix.caches`.
 *
 * @param caches
 *   the settings of each cache by its name
 */
case class CachesSettings(caches: Map[String, CacheSettings] = Map.empty) {

  /** The settings of the cache `name`, or the defaults when the configuration does not name it. */
  def of(name: String): CacheSettings = caches.getOrElse(name, CacheSettings())
}

/** Reading the settings of caches. */
object CachesSettings {

  /** The section above `coilix.caches`, bound so that the field `caches` is the section of the caches. */
  val path: String = "coilix"

  /** The settings of the caches in `environment`. */
  def from(environment: Environment): CachesSettings =
    environment.get[CachesSettings](path).getOrElse(CachesSettings())
}
