package com.example
package metrics

import com.example.PaymentMethod
import dev.coilix.metrics.MetricsExposition
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite

class CheckoutTest extends CatsEffectSuite with CoilixIOSuite {
  private val setup = CoilixTestSetup.forPackages("com.example.metrics")

  coilixTest("counts the orders and the payment methods that no case knows", setup) {
    val checkout = bean[Checkout]
    for {
      _    <- checkout.pay(PaymentMethod.Card, 20) *> checkout.pay(PaymentMethod.Other("gift-card"), 5)
      text <- bean[MetricsExposition].render
    } yield {
      assert(text.contains("shop_orders_total{method=\"card\"} 1\n"), text)
      assert(text.contains("shop_orders_total{method=\"other\"} 1\n"), text)
      assert(text.contains("shop_payment_seconds_count 2\n"), text)
      assert(text.contains("coilix_unrecognized_values_total{kind=\"PaymentMethod\",value=\"gift-card\"} 1\n"), text)
    }
  }
}
