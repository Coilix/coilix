package com.example
package replicas

import dev.coilix.annotation.Component
import java.util.concurrent.atomic.AtomicReference

@Component
class PriceCache {
  private val prices = AtomicReference(Map("tea" -> BigDecimal(4), "coffee" -> BigDecimal(6)))

  def clear(sku: String): Int = prices.updateAndGet(_ - sku).size

  def skus: Set[String] = prices.get.keySet
}
