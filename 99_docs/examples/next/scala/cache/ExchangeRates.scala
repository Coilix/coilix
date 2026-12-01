package com.example
package cache

import cats.effect.IO
import dev.coilix.annotation.Service
import dev.coilix.cache.Cache

@Service
final class ExchangeRates(rates: Cache[String, BigDecimal], bank: Bank) {
  def rate(currency: String): IO[BigDecimal] =
    rates.getOrLoad(currency)(bank.rate(currency))
}
