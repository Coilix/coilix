package dev.coilix.common

import cats.effect.IO

/**
 * A service that starts and stops in `IO`, such as a client that opens a connection or a cache that loads its entries.
 *
 * In a Coilix context the container treats both methods as lifecycle methods of the bean: `start` runs after the bean is
 * created, like a `@PostConstruct` method returning `IO[Unit]`, and `stop` when the context closes, like a `@PreDestroy`
 * method, so the bean needs no annotations. A bean made by a `Resource` leaves them to that resource. Outside a context,
 * `ResourceIO.lifecycle` makes the service a resource that starts it when acquired and stops it when released:
 *
 * ```scala
 * case class PriceCache(prices: PriceRepository, entries: Ref[IO, Map[Sku, Price]]) extends ServiceLifecycle {
 *   override def start: IO[Unit] = prices.all.flatMap(all => entries.set(all.map(price => price.sku -> price).toMap))
 *
 *   override def stop: IO[Unit] = entries.set(Map.empty)
 * }
 *
 * val cache: ResourceIO[PriceCache] = ResourceIO.lifecycleEval(IO.ref(Map.empty[Sku, Price]).map(PriceCache(prices, _)))
 * ```
 */
trait ServiceLifecycle {

  /** Prepares the service before it is used; by default does nothing. */
  def start: IO[Unit] = IO.unit

  /** Releases what the service holds after its last use; by default does nothing. */
  def stop: IO[Unit] = IO.unit
}
