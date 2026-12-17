package dev.coilix.entity

import cats.effect.IO
import munit.FunSuite

final class EntityChangeListenerTest extends FunSuite {

  private case class OrderLog() extends EntityChangeListener {
    override def onChange[E <: Entity](change: Change[E]): IO[Unit] = IO.unit
  }

  private object AuditTrail extends EntityChangeListener {
    override def onChange[E <: Entity](change: Change[E]): IO[Unit] = IO.unit
  }

  private case class Named() extends EntityChangeListener {
    override def name: String = "orders"

    override def onChange[E <: Entity](change: Change[E]): IO[Unit] = IO.unit
  }

  test("names a listener after its class or its object, unless it names itself") {
    assertEquals((OrderLog().name, AuditTrail.name, Named().name), ("OrderLog", "AuditTrail", "orders"))
  }

  test("names a listener without a simple name after its full class name") {
    val anonymous = new EntityChangeListener {
      override def onChange[E <: Entity](change: Change[E]): IO[Unit] = IO.unit
    }
    assertEquals(anonymous.name, anonymous.getClass.getName)
  }
}
