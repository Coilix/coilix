package dev.coilix.cqrs
package shop

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.common.EitherIO

case class IntruderGuard() extends AccessGuard[String, Record, CommandFailure, ShopReader] {
  override def check(command: AnyCommand, key: String, before: Option[Record], origin: CommandOrigin)(using
    reader: ShopReader
  ): EitherIO[CommandFailure, Unit] =
    if (reader.principal.contains("intruder") && before.nonEmpty) EitherT.leftT[IO, Unit](CommandFailure.Forbidden(key))
    else EitherT.rightT[IO, CommandFailure](())
}
