package dev.coilix.cqrs
package shop

import cats.effect.IO
import cats.effect.Ref
import cats.effect.Resource
import dev.coilix.common.ResourceIO

case class ShopContexts(journal: Ref[IO, List[String]]) extends CommandContextFactory[ShopWriter, ShopReader] {
  override def contexts(origin: CommandOrigin): ResourceIO[CommandContexts[ShopWriter, ShopReader]] =
    Resource.pure(CommandContexts(ShopWriter(journal), ShopReader(origin.principal.map(_.id))))
}
