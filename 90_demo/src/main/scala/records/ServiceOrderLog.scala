package dev.coilix.demo
package records

import cats.effect.IO
import dev.coilix.annotation.Component
import dev.coilix.annotation.ConditionalOnProperty
import dev.coilix.annotation.Slf4s
import dev.coilix.entity.Change
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityChangeListener

/** Logs every change of a service order, whichever service made it. */
@Component
@ConditionalOnProperty(name = "coilix.elasticsearch.clusters.default")
@Slf4s
case class ServiceOrderLog() extends EntityChangeListener {

  override def onChange[E <: Entity](change: Change[E]): IO[Unit] =
    change.after.orElse(change.before).map(_.entity) match {
      case Some(order: ServiceOrder) => logF.info(s"Service order ${order.number}: ${change.kind}, total ${order.total}")
      case _                         => IO.unit
    }
}
