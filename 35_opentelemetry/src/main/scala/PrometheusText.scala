package dev.coilix.opentelemetry

import io.opentelemetry.api.common.Attributes
import io.opentelemetry.sdk.metrics.data.HistogramPointData
import io.opentelemetry.sdk.metrics.data.MetricData
import io.opentelemetry.sdk.metrics.data.MetricDataType
import io.opentelemetry.sdk.metrics.data.PointData
import scala.jdk.CollectionConverters.*

/**
 * Writes metrics of the OpenTelemetry SDK in the Prometheus text format 0.0.4: a `# HELP` and `# TYPE` line for each metric
 * and a line for each series. Monotonic sums are counters, other sums and gauges are gauges, and histograms have `_bucket`
 * lines with cumulative counts up to `le="+Inf"`, a `_sum` and a `_count`. Characters that Prometheus does not allow in names
 * become `_`.
 */
object PrometheusText {

  /** The media type of the format. */
  val contentType: String = "text/plain; version=0.0.4; charset=utf-8"

  /** The text of `metrics`, sorted by name. */
  def render(metrics: List[MetricData]): String =
    metrics.sortBy(_.getName).map(family).mkString

  private def family(metric: MetricData): String = {
    val name = sanitized(metric.getName)
    val help = Option(metric.getDescription).filter(_.nonEmpty).fold("")(text => s"# HELP $name ${escapedHelp(text)}\n")
    help + s"# TYPE $name ${typeOf(metric)}\n" + samples(name, metric).mkString
  }

  private def typeOf(metric: MetricData): String =
    metric.getType match {
      case MetricDataType.LONG_SUM if metric.getLongSumData.isMonotonic     => "counter"
      case MetricDataType.DOUBLE_SUM if metric.getDoubleSumData.isMonotonic => "counter"
      case MetricDataType.HISTOGRAM                                         => "histogram"
      case _                                                                => "gauge"
    }

  private def samples(name: String, metric: MetricData): List[String] =
    metric.getType match {
      case MetricDataType.LONG_SUM     => metric.getLongSumData.getPoints.asScala.toList.map(longLine(name, _))
      case MetricDataType.DOUBLE_SUM   => metric.getDoubleSumData.getPoints.asScala.toList.map(doubleLine(name, _))
      case MetricDataType.LONG_GAUGE   => metric.getLongGaugeData.getPoints.asScala.toList.map(longLine(name, _))
      case MetricDataType.DOUBLE_GAUGE => metric.getDoubleGaugeData.getPoints.asScala.toList.map(doubleLine(name, _))
      case MetricDataType.HISTOGRAM    => metric.getHistogramData.getPoints.asScala.toList.flatMap(histogram(name, _))
      case _                           => Nil
    }

  private def longLine(name: String, point: io.opentelemetry.sdk.metrics.data.LongPointData): String =
    line(name, point, point.getValue.toString)

  private def doubleLine(name: String, point: io.opentelemetry.sdk.metrics.data.DoublePointData): String =
    line(name, point, number(point.getValue))

  private def histogram(name: String, point: HistogramPointData): List[String] = {
    val bounds     = point.getBoundaries.asScala.toList.map(bound => number(bound.doubleValue)) :+ "+Inf"
    val cumulative = point.getCounts.asScala.toList.map(_.longValue).scanLeft(0L)(_ + _).drop(1)
    bounds.zip(cumulative).map(bucket(name, point, _)) ++
      List(line(s"${name}_sum", point, number(point.getSum)), line(s"${name}_count", point, point.getCount.toString))
  }

  private def bucket(name: String, point: HistogramPointData, upTo: (String, Long)): String =
    lineWith(s"${name}_bucket", labels(point.getAttributes) :+ ("le" -> upTo._1), upTo._2.toString)

  private def line(name: String, point: PointData, value: String): String =
    lineWith(name, labels(point.getAttributes), value)

  private def lineWith(name: String, pairs: List[(String, String)], value: String): String = {
    val shown = if (pairs.isEmpty) "" else pairs.map(label).mkString("{", ",", "}")
    s"$name$shown $value\n"
  }

  private def label(pair: (String, String)): String =
    pair._1 + "=\"" + escapedLabel(pair._2) + "\""

  private def labels(attributes: Attributes): List[(String, String)] =
    attributes.asMap.asScala.toList.map((key, value) => sanitized(key.getKey) -> String.valueOf(value)).sortBy(_._1)

  private def number(value: Double): String =
    if (value.isNaN) "NaN"
    else if (value.isPosInfinity) "+Inf"
    else if (value.isNegInfinity) "-Inf"
    else value.toString

  private def sanitized(name: String): String = {
    val replaced = name.map(character => if (allowed(character)) character else '_')
    if (replaced.headOption.exists(_.isDigit)) s"_$replaced" else replaced
  }

  private def allowed(character: Char): Boolean =
    (character < 128 && character.isLetterOrDigit) || character == '_' || character == ':'

  private def escapedHelp(text: String): String =
    text.replace("\\", "\\\\").replace("\n", "\\n")

  private def escapedLabel(text: String): String =
    escapedHelp(text).replace("\"", "\\\"")
}
