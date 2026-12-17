package com.example
package entities

import cats.effect.IO
import dev.coilix.annotation.Component
import dev.coilix.annotation.Slf4s
import dev.coilix.entity.Change
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityChangeListener

@Component
@Slf4s
case class OrderLog() extends EntityChangeListener {

  override def onChange[E <: Entity](change: Change[E]): IO[Unit] =
    change.after.map(_.entity) match {
      case Some(order: Order) => logF.info(s"Order ${order.number} is ${order.status} (${change.kind})")
      case _                  => IO.unit
    }
}
