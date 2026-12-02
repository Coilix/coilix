package dev.coilix.cache
package catalog

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.annotation.Async
import dev.coilix.annotation.CacheEvict
import dev.coilix.annotation.Cacheable
import dev.coilix.annotation.Component
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@Component
final class WarehousePartCatalog extends PartCatalog {
  private val prices  = ConcurrentHashMap[String, Int](java.util.Map.of("brake", 120, "filter", 30))
  private val counted = AtomicInteger()

  @Cacheable("prices")
  override def price(part: String): IO[Int] =
    IO(counted.incrementAndGet()) *> IO(Option(prices.get(part)).getOrElse(0))

  @Cacheable("prices")
  override def find(part: String): EitherT[IO, String, Int] =
    EitherT(IO(counted.incrementAndGet()) *> IO(Option(prices.get(part)).toRight(s"no part $part")))

  @Cacheable(value = "quotes", key = Array(0))
  override def priceIn(part: String, currency: String): IO[String] =
    IO(counted.incrementAndGet()) *> IO(s"${prices.get(part)} $currency")

  @CacheEvict(value = "prices", key = Array(0))
  override def reprice(part: String, price: Int): IO[Unit] =
    IO(prices.put(part, price)).void

  @CacheEvict(value = "prices", key = Array(0))
  override def rename(part: String, name: String): EitherT[IO, String, Unit] =
    EitherT.fromEither[IO](if (name.isBlank) Left("blank name") else Right(()))

  @CacheEvict(value = "prices", allEntries = true)
  override def clear: IO[Unit] = IO.unit

  @Async
  @Cacheable("stock")
  override def stock(part: String): IO[String] =
    IO(counted.incrementAndGet()) *> IO(s"$part on ${Thread.currentThread.getName}")

  override def calls: Int = counted.get
}
