package com.example
package cache
package parts

import cats.data.EitherT
import cats.effect.IO
import cats.effect.Ref
import dev.coilix.annotation.CacheEvict
import dev.coilix.annotation.Cacheable
import dev.coilix.annotation.Service
import dev.coilix.common.EitherIO

@Service
final class SupplierPartPrices extends PartPrices {
  val prices: Ref[IO, Map[String, BigDecimal]] = Ref.unsafe(Map("brake-pad" -> BigDecimal(42)))

  @Cacheable("part-prices")
  override def price(part: String): EitherIO[String, BigDecimal] =
    EitherT(prices.get.map(_.get(part).toRight(s"no price for $part")))

  @CacheEvict(value = "part-prices", key = Array(0))
  override def change(part: String, price: BigDecimal): IO[Unit] =
    prices.update(_.updated(part, price))
}
