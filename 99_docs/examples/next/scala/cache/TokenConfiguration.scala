package com.example
package cache

import cats.effect.IO
import dev.coilix.annotation.Bean
import dev.coilix.annotation.Configuration
import dev.coilix.cache.Cache
import dev.coilix.cache.CacheOptions
import dev.coilix.cache.Caches
import dev.coilix.common.ResourceIO
import scala.concurrent.duration.FiniteDuration

final case class Token(value: String, expiresIn: FiniteDuration)

@Configuration
final class TokenConfiguration {
  @Bean
  def tokenCache(caches: Caches): ResourceIO[Cache[String, Token]] =
    caches.resource[String, Token](
      "tokens",
      CacheOptions[String, Token](timeToLive = token => Some(token.expiresIn))
        .withRemovalListener((id, _, reason) => IO.println(s"token $id removed: $reason"))
    )
}
