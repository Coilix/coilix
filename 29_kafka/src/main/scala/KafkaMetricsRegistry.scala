package dev.coilix.kafka

import cats.effect.IO
import cats.effect.Resource
import dev.coilix.common.ResourceIO
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference

/**
 * The metrics of the Kafka clients of one context, which their [[dev.coilix.kafka.KafkaMetricsReporter]]s keep while the
 * clients are open, so that metrics read them when they are collected.
 *
 * Kafka creates the reporters itself, outside the context, so registries are found by their `id` among the open ones; the
 * registry and the reporters are read on the threads of Kafka and of the metrics, so they use `AtomicReference`s.
 */
@SuppressWarnings(Array("dev.coilix.warts.ThreadPrimitives"))
case class KafkaMetricsRegistry(id: String, reporters: AtomicReference[List[KafkaMetricsReporter]]) {

  /** The numeric metrics of the open clients now, read synchronously. */
  def current: List[KafkaMetricValue] =
    reporters.get.flatMap(_.values)

  /** The numeric metrics of the open clients. */
  def snapshot: IO[List[KafkaMetricValue]] =
    IO(current)

  private[kafka] def add(reporter: KafkaMetricsReporter): Unit = {
    reporters.updateAndGet(reporter :: _)
    ()
  }

  private[kafka] def remove(reporter: KafkaMetricsReporter): Unit = {
    reporters.updateAndGet(_.filterNot(_.eq(reporter)))
    ()
  }
}

/** The open registries. */
@SuppressWarnings(Array("dev.coilix.warts.ThreadPrimitives"))
object KafkaMetricsRegistry {

  private val open = AtomicReference(Map.empty[String, KafkaMetricsRegistry])

  /** A new registry that reporters find while the resource is open. */
  def resource: ResourceIO[KafkaMetricsRegistry] =
    Resource.make(IO {
      val registry = KafkaMetricsRegistry(UUID.randomUUID.toString, AtomicReference(Nil))
      open.updateAndGet(_.updated(registry.id, registry))
      registry
    })(registry => IO(open.updateAndGet(_.removed(registry.id))).void)

  /** The open registry with `id`. */
  def find(id: String): Option[KafkaMetricsRegistry] =
    open.get.get(id)
}
