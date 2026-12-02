package com.example
package cache
package parts

import dev.coilix.context.ProxiedBean
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite

final class PartPricesTest extends CatsEffectSuite with CoilixIOSuite {
  private given CoilixTestSetup = CoilixTestSetup.forPackages("com.example.cache.parts")

  coilixTest("keeps a price until it changes and does not keep a missing one") {
    val prices   = bean[PartPrices]
    val supplier = ProxiedBean.unwrap(prices) match {
      case found: SupplierPartPrices => found
      case other => fail(s"Unexpected bean: $other")
    }
    for {
      first   <- prices.price("brake-pad").value
      _       <- supplier.prices.update(_.updated("brake-pad", BigDecimal(45)))
      kept    <- prices.price("brake-pad").value
      _       <- prices.change("brake-pad", BigDecimal(48))
      changed <- prices.price("brake-pad").value
      missing <- prices.price("wiper").value
    } yield assertEquals(
      (first, kept, changed, missing),
      (Right(BigDecimal(42)), Right(BigDecimal(42)), Right(BigDecimal(48)), Left("no price for wiper"))
    )
  }
}
