package dev.coilix.entity

import cats.effect.IO

/**
 * Hears every change a repository made, after the store accepted it, as a bean of the application. A failure of a listener
 * is logged and counted under its [[name]] and does not undo the change.
 *
 * ```scala
 * @Component
 * case class OrderLog() extends EntityChangeListener {
 *   override def onChange[E <: Entity](change: Change[E]): IO[Unit] =
 *     if (change.entityType == Order) logF.info(s"Order ${change.kind}") else IO.unit
 * }
 * ```
 */
trait EntityChangeListener {

  /**
   * The name of the listener in logs and in the label `listener` of metrics, which must stay the same between versions; the
   * simple name of its class by default, such as `OrderLog`, and the full name for a class without a simple name.
   */
  def name: String = EntityChangeListener.nameOf(getClass)

  /** Hears `change`. */
  def onChange[E <: Entity](change: Change[E]): IO[Unit]
}

/** The names of listeners. */
object EntityChangeListener {

  /** The simple name of `listenerClass` without the `$` of an object, or its full name when it has no simple name. */
  def nameOf(listenerClass: Class[?]): String =
    Option(listenerClass.getSimpleName).map(_.stripSuffix("$")).filter(_.nonEmpty).getOrElse(listenerClass.getName)
}
