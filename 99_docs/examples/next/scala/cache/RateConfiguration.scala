package com.example
package cache

import dev.coilix.annotation.Bean
import dev.coilix.annotation.Configuration
import dev.coilix.cache.Cache
import dev.coilix.cache.Caches
import dev.coilix.common.ResourceIO

@Configuration
final class RateConfiguration {
  @Bean
  def rateCache(caches: Caches): ResourceIO[Cache[String, BigDecimal]] =
    caches.resource[String, BigDecimal]("rates")
}
