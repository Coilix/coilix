package dev.coilix.cqrs
package shop

import cats.effect.IO
import cats.effect.Ref

case class ShopWriter(journal: Ref[IO, List[String]])
