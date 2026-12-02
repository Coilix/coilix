package com.example
package metrics

import cats.effect.IO
import com.example.PaymentMethod
import dev.coilix.annotation.Service
import dev.coilix.config.enums.OpenEnums.reportIfOther
import dev.coilix.metrics.Metrics

@Service
case class Checkout(metrics: Metrics) {
  private val orders   = metrics.counter("shop_orders_total", "Orders paid at the checkout")
  private val payments = metrics.histogram("shop_payment_seconds", "Durations of payments", "s")

  def pay(method: PaymentMethod, amount: BigDecimal): IO[String] =
    payments.timed(charged(method.reportIfOther, amount)) <* orders.increment("method" -> methodOf(method))

  private def charged(method: PaymentMethod, amount: BigDecimal): IO[String] =
    IO.pure(s"paid $amount by $method")

  private def methodOf(method: PaymentMethod): String =
    method match {
      case PaymentMethod.Other(_) => "other"
      case known                  => known.toString.toLowerCase
    }
}
