package dev.coilix.cache
package invalid

import cats.effect.IO
import dev.coilix.annotation.Cacheable
import dev.coilix.annotation.Component

@Component
final class WithoutTrait {
  @Cacheable("values")
  def value(key: String): IO[String] = IO.pure(key)
}
