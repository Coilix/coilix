package dev.coilix.processing

import munit.CatsEffectSuite

final class DeliveryCountsTest extends CatsEffectSuite {

  test("counts the deliveries of an element until it is settled") {
    for {
      counts <- DeliveryCounts.create
      first  <- counts.delivered("order-1")
      second <- counts.delivered("order-1")
      other  <- counts.delivered("order-2")
      _      <- counts.settled("order-1")
      again  <- counts.delivered("order-1")
      size   <- counts.size
    } yield assertEquals((first, second, other, again, size), (1, 2, 1, 1, 2))
  }
}
