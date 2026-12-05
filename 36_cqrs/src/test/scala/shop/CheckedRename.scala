package dev.coilix.cqrs
package shop

import cats.data.EitherT
import cats.effect.IO
import cats.effect.Ref
import dev.coilix.common.i18n.Message

case class CheckedRename(id: String, name: String, calls: Ref[IO, Int]) extends ShopUpdate[Product] {
  override def key(using ShopReader) = id

  override def validate(using reader: ShopReader): Step[CommandFailure, Unit] =
    if (name == "reserved") EitherT.leftT[IO, Unit](CommandFailure.Rejected(Message("shop.reserved", "Reserved")))
    else EitherT.rightT[IO, CommandFailure](())

  override def update(existing: Product)(using ShopReader) =
    calls.update(_ + 1).as(ShopOutcome.set(existing.copy(name = name)))
}
