package dev.coilix.cache
package invalid

import cats.effect.IO
import dev.coilix.annotation.Cacheable
import dev.coilix.annotation.Component

@Component
final class BlankName extends Lookup {
  @Cacheable(" ")
  override def value(key: String): IO[String] = IO.pure(key)

  override def plain(key: String): String = key
}
