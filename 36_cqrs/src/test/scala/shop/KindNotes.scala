package dev.coilix.cqrs
package shop

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.common.EitherIO

case class KindNotes() extends OutcomeEnricher[String, Record, ShopOutcome, CommandFailure, ShopReader] {
  override def enrich[S <: Record](key: String, change: Change[S], outcome: ShopOutcome[S])(using
    ShopReader
  ): EitherIO[CommandFailure, ShopOutcome[S]] =
    EitherT.rightT[IO, CommandFailure](outcome.note(s"kind:${change.kind}"))
}
