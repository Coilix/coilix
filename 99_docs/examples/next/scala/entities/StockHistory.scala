package com.example
package entities

import cats.effect.IO
import dev.coilix.annotation.Service
import dev.coilix.entity.EntityRepository
import fs2.Stream

@Service
case class StockHistory(entities: EntityRepository) {

  def load(sku: String, pieces: Stream[IO, Int]): IO[Long] =
    pieces
      .evalMap(count => StockReadingId.newIdRoutedBy(ProductId.ofKey(ProductId.BySku(sku))).map(StockReading(_, sku, count)))
      .through(entities.sink(StockReading))
      .filter(_.result.isRight)
      .compile
      .count

  def lowest(sku: String): IO[Option[Int]] =
    entities.stream(StockReading, StockReading.sku === sku).map(_.entity.pieces).reduce(_ min _).compile.last
}
