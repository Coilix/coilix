package com.example
package catseffect

import cats.effect.IO
import dev.coilix.annotation.Component
import dev.coilix.common.ServiceLifecycle
import java.util.concurrent.atomic.AtomicReference

@Component
class ShippingRates extends ServiceLifecycle {
  private val rates = AtomicReference(Map.empty[String, BigDecimal])

  def rateTo(country: String): Option[BigDecimal] = rates.get.get(country)

  override def start: IO[Unit] =
    IO.blocking(Map("PL" -> BigDecimal(15), "DE" -> BigDecimal(25))).map(rates.set)

  override def stop: IO[Unit] =
    IO(rates.set(Map.empty))
}
