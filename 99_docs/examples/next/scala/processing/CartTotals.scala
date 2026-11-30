package com.example
package processing

import cats.effect.IO
import dev.coilix.processing.ElementContext
import dev.coilix.processing.Shard
import dev.coilix.processing.StatefulProcessor
import dev.coilix.processing.Step
import dev.coilix.processing.annotation.Processor
import fs2.Stream

@Processor
final class CartTotals(checkouts: Checkouts) extends StatefulProcessor[String, String, Int, String] {
  override val id: ShopProcessor = ShopProcessor.CartTotals

  override def source(shard: Shard): Stream[IO, String] =
    Stream("cart-1:20", "cart-2:5", "cart-1:15", "cart-1:checkout")

  override def key(event: String): String = event.takeWhile(_ != ':')

  override def initial(cart: String): Int = 0

  override def step(total: Int, event: String, context: ElementContext): IO[Step[Int, String]] =
    event.dropWhile(_ != ':').drop(1) match {
      case "checkout" => IO.pure(Step.done(List(s"${key(event)} paid $total")))
      case amount     => IO.pure(Step.update(total + amount.toInt))
    }

  override def emit(paid: List[String], shard: Shard): IO[Unit] = checkouts.saveAll(paid)
}
