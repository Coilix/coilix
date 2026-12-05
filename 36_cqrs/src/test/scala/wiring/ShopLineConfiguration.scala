package dev.coilix.cqrs
package wiring

import cats.effect.IO
import cats.effect.Ref
import dev.coilix.annotation.Bean
import dev.coilix.annotation.Configuration
import dev.coilix.cqrs.shop.Record
import dev.coilix.cqrs.shop.ShopOutcome
import dev.coilix.cqrs.shop.ShopReader
import dev.coilix.cqrs.shop.ShopStore
import dev.coilix.cqrs.shop.ShopWriter
import dev.coilix.cqrs.shop.TestShop

@Configuration
final class ShopLineConfiguration {

  @Bean
  def shopStore: IO[ShopStore] = ShopStore.create

  @Bean
  def shopLine(store: ShopStore): IO[CommandLine[String, Record, ShopOutcome, CommandFailure, ShopWriter, ShopReader]] =
    Ref.of[IO, List[String]](Nil).map(journal => TestShop.lineOf(store, journal))
}
