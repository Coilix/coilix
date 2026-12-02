package dev.coilix.cache
package invalid

import cats.effect.IO
import dev.coilix.annotation.Cacheable
import dev.coilix.annotation.Component

@Component
final class PlainResult extends Lookup {
  override def value(key: String): IO[String] = IO.pure(key)

  @Cacheable("values")
  override def plain(key: String): String = key
}
