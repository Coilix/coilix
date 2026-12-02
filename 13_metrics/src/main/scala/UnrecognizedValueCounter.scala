package dev.coilix.metrics

import dev.coilix.common.ResourceIO
import dev.coilix.common.unrecognized.UnrecognizedValue
import dev.coilix.common.unrecognized.UnrecognizedValues
import io.opentelemetry.api.common.Attributes
import io.opentelemetry.api.metrics.LongCounter
import io.opentelemetry.api.metrics.Meter
import java.util.concurrent.atomic.AtomicReference

/**
 * Counts the values that no case of an open enum knows in `coilix_unrecognized_values_total`, tagged with `kind` (the enum)
 * and `value`. Only the first [[dev.coilix.metrics.UnrecognizedValueCounter.distinctValues]] values of each enum get their
 * own series and later ones are counted as `value = "<other>"`, so made-up values cannot multiply the series.
 *
 * The reports come from synchronous code, such as a JSON decoder, on the thread that read the value, so the set of seen
 * values is kept in an `AtomicReference` instead of a `Ref`.
 */
@SuppressWarnings(Array("dev.coilix.warts.ThreadPrimitives"))
case class UnrecognizedValueCounter(counter: LongCounter, seen: AtomicReference[Map[String, Set[String]]]) {

  /** Counts `value`. */
  def count(value: UnrecognizedValue): Unit = {
    val known = seen.updateAndGet(current => remembered(current, value))
    val shown = if (known.getOrElse(value.kind, Set.empty).contains(value.name)) value.name else UnrecognizedValueCounter.other
    counter.add(1L, Attributes.builder().put("kind", value.kind).put("value", shown).build())
  }

  private def remembered(current: Map[String, Set[String]], value: UnrecognizedValue): Map[String, Set[String]] = {
    val names = current.getOrElse(value.kind, Set.empty)
    if (names.sizeIs >= UnrecognizedValueCounter.distinctValues) current else current.updated(value.kind, names + value.name)
  }
}

/** Creates the counter and connects it to [[dev.coilix.common.unrecognized.UnrecognizedValues]]. */
@SuppressWarnings(Array("dev.coilix.warts.ThreadPrimitives"))
object UnrecognizedValueCounter {

  /** The name of the counter. */
  val name: String = "coilix_unrecognized_values_total"

  /** How many values of one enum get their own series. */
  val distinctValues: Int = 100

  /** The value tag of the values past [[distinctValues]]. */
  val other: String = "<other>"

  /** A counter on `meter`. */
  def apply(meter: Meter): UnrecognizedValueCounter =
    UnrecognizedValueCounter(
      meter.counterBuilder(name).setDescription("Values that no case of an open enum knows, kept as Other").build(),
      AtomicReference(Map.empty)
    )

  /** A counter on `meter` that hears the reports while the resource is open. */
  def listening(meter: Meter): ResourceIO[UnrecognizedValueCounter] = {
    val counter = UnrecognizedValueCounter(meter)
    UnrecognizedValues.listening(counter.count).map(_ => counter)
  }
}
