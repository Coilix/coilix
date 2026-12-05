package dev.coilix.cqrs

import dev.coilix.cqrs.shop.AddProduct
import dev.coilix.cqrs.shop.Product
import dev.coilix.cqrs.shop.ShopStore
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite

class CqrsModuleTest extends CatsEffectSuite with CoilixIOSuite {
  private val setup =
    CoilixTestSetup.forPackages("dev.coilix.cqrs.wiring").withProperties("coilix.cqrs.conflict-retry.max-attempts" -> "5")

  coilixTest("sends commands to the command line beans and reads the retries from the configuration", setup) {
    for {
      origin <- CommandOrigin.of(None, CommandSource.Code)
      result <- bean[CommandBus].send(AddProduct("p1", "Tea", 5), origin).value
      stored <- bean[ShopStore].state("p1")
    } yield {
      assertEquals(result.map(_.change.kind), Right(ChangeKind.Created))
      assertEquals(stored, Some(Product("p1", "Tea", 5)))
      assertEquals(bean[CqrsSettings].conflictRetry.maxAttempts, 5)
    }
  }
}
