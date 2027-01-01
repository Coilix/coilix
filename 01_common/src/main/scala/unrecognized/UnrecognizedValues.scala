package dev.coilix.common
package unrecognized

import cats.effect.IO
import cats.effect.Resource
import java.util.concurrent.atomic.AtomicReference
import org.slf4j.Logger
import org.slf4j.LoggerFactory

/**
 * Collects the values that no case of an open enum knows, so an application learns that another system sends something new.
 *
 * Reading the configuration and JSON meets such values in synchronous code without a context, so the reports go to this one
 * place in the JVM. Each pair of enum and value is logged once as a warning on the logger `coilix.unrecognized-values`, which
 * the level of that logger switches off, and every report goes to the listeners, such as the counter of the metrics module.
 * After [[dev.coilix.common.unrecognized.UnrecognizedValues.remembered]] pairs only the listeners hear about new ones, so
 * made-up values cannot fill the memory.
 */
object UnrecognizedValues {

  /** The name of the logger of the warnings. */
  val loggerName: String = "coilix.unrecognized-values"

  /** How many pairs of enum and value are logged and remembered. */
  val remembered: Int = 1000

  private case class State(seen: Set[(String, String)], listeners: Map[Long, UnrecognizedValue => Unit], next: Long)

  private val log: Logger = LoggerFactory.getLogger(loggerName)

  private val state: AtomicReference[State] = AtomicReference(State(Set.empty, Map.empty, 0L))

  /** Reports `value`: logs it if its pair is new and passes it to every listener. */
  def report(value: UnrecognizedValue): Unit = {
    val before = state.getAndUpdate(current => current.copy(seen = remembering(current.seen, value)))
    warn(before.seen, value)
    before.listeners.values.foreach(_(value))
  }

  /** Passes every report to `listener` while the resource is open. */
  def listening(listener: UnrecognizedValue => Unit): ResourceIO[Unit] =
    Resource.make(IO(register(listener)))(id => IO(unregister(id))).map(_ => ())

  private def remembering(seen: Set[(String, String)], value: UnrecognizedValue): Set[(String, String)] =
    if (seen.sizeIs >= remembered) seen else seen + (value.kind -> value.name)

  private def warn(seen: Set[(String, String)], value: UnrecognizedValue): Unit =
    if (!seen.contains(value.kind -> value.name) && seen.sizeIs < remembered)
      log.warn(
        List(
          s"Unrecognized ${value.kind} '${value.name}' at ${value.location}, kept as Other;",
          "further occurrences of it are only counted"
        ).mkString(" ")
      )

  private def register(listener: UnrecognizedValue => Unit): Long =
    state.getAndUpdate(current =>
      current.copy(listeners = current.listeners.updated(current.next, listener), next = current.next + 1)
    ).next

  private def unregister(id: Long): Unit = {
    val _ = state.updateAndGet(current => current.copy(listeners = current.listeners - id))
  }
}
