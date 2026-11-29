package com.example
package kafka

import cats.effect.IO
import dev.coilix.annotation.Service

@Service
case class OrderArchive() {

  def saveAll(customers: List[String]): IO[Unit] = IO.unit
}
