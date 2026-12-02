package dev.coilix.cache
package catalog

import cats.data.EitherT
import cats.effect.IO

trait PartCatalog {
  def price(part: String): IO[Int]

  def find(part: String): EitherT[IO, String, Int]

  def priceIn(part: String, currency: String): IO[String]

  def reprice(part: String, price: Int): IO[Unit]

  def rename(part: String, name: String): EitherT[IO, String, Unit]

  def clear: IO[Unit]

  def stock(part: String): IO[String]

  def calls: Int
}
