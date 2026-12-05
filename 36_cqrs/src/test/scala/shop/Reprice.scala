package dev.coilix.cqrs
package shop

import cats.effect.IO
import dev.coilix.annotation.Registered
import dev.coilix.common.i18n.Message

case class Reprice(id: String, price: Int, override val conflictRetry: Option[ConflictRetry] = None) extends ShopUpdate[Product] {
  override def key(using ShopReader) = id

  override def update(existing: Product)(using ShopReader) =
    if (price < 0) fail(CommandFailure.Rejected(Message("shop.free", "No free products")))
    else IO.pure(ShopOutcome.set(existing.copy(price = price)))
}

@Registered
object Reprice extends CommandType[Reprice, Record]
