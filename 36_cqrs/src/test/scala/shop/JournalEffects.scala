package dev.coilix.cqrs
package shop

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.common.i18n.Message

case class JournalEffects() extends OutcomeEffects[String, Record, ShopOutcome, CommandFailure, ShopWriter] {
  override def apply(key: String, change: Change[Record], outcome: ShopOutcome[Record])(using
    writer: ShopWriter
  ): EitherIO[CommandFailure, Unit] =
    if (outcome.notes.contains("break")) EitherT.leftT[IO, Unit](CommandFailure.Rejected(Message("shop.broken", "Broken")))
    else EitherT.liftF(writer.journal.update(_ :+ s"$key:${change.kind}"))

  override def recover(key: String, change: Change[Record], outcome: ShopOutcome[Record], error: CommandFailure)(using
    writer: ShopWriter
  ): EitherIO[CommandFailure, Unit] =
    if (outcome.notes.contains("recover")) EitherT.liftF(writer.journal.update(_ :+ s"$key:later"))
    else super.recover(key, change, outcome, error)
}
