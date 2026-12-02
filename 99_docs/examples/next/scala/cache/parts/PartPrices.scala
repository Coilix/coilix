package com.example
package cache
package parts

import cats.effect.IO
import dev.coilix.common.EitherIO

trait PartPrices {
  def price(part: String): EitherIO[String, BigDecimal]

  def change(part: String, price: BigDecimal): IO[Unit]
}
