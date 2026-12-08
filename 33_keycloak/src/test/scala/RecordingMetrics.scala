package dev.coilix.keycloak

import cats.effect.IO
import cats.effect.Ref
import dev.coilix.metrics.MetricCounter
import dev.coilix.metrics.MetricGauge
import dev.coilix.metrics.MetricHistogram
import dev.coilix.metrics.Metrics

/** Keeps each recorded counter step and histogram value as the name of the metric with its tags. */
final case class RecordingMetrics(lines: Ref[IO, List[String]]) extends Metrics {

  override def counter(name: String, description: String, unit: String): MetricCounter =
    (_, tags) => recorded(name, tags)

  override def gauge(name: String, description: String, unit: String): MetricGauge =
    (_, _) => IO.unit

  override def histogram(name: String, description: String, unit: String): MetricHistogram =
    (_, tags) => recorded(name, tags)

  def keycloak: KeycloakMetrics = KeycloakMetrics(this)

  private def recorded(name: String, tags: Seq[(String, String)]): IO[Unit] =
    lines.update(_ :+ s"$name${tags.map((key, value) => s"$key=$value").mkString("{", ",", "}")}")
}

object RecordingMetrics {

  def make: IO[RecordingMetrics] = Ref.of[IO, List[String]](Nil).map(RecordingMetrics(_))
}
