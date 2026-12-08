package dev.coilix.metrics

/**
 * The metrics and tags left out by `coilix.metrics` and the [[dev.coilix.metrics.MetricFilter]] beans together, which the
 * OpenTelemetry SDK applies as its views.
 *
 * @param disabled
 *   the names, with `*`, of the metrics not to record
 * @param droppedTags
 *   the tags to leave out, for the names, with `*`, of the metrics
 */
case class MetricSelection(disabled: List[String], droppedTags: Map[String, Set[String]]) {

  /** Whether the metric `name` is not recorded. */
  def isDisabled(name: String): Boolean =
    disabled.exists(MetricSelection.matches(_, name))

  /** The tags left out of the metric `name`. */
  def droppedTagsOf(name: String): Set[String] =
    droppedTags.collect { case (pattern, tags) if MetricSelection.matches(pattern, name) => tags }.flatten.toSet
}

/** Joins the settings and the filters. */
object MetricSelection {

  /** Nothing left out. */
  val all: MetricSelection = MetricSelection(Nil, Map.empty)

  /** What `settings` and `filters` leave out together. */
  def of(settings: MetricsSettings, filters: List[MetricFilter]): MetricSelection =
    MetricSelection(
      (settings.disabled                                ++ filters.flatMap(_.disabled)).distinct,
      (settings.dropTags.view.mapValues(_.toSet).toList ++ filters.flatMap(_.droppedTags))
        .groupMapReduce(_._1)(_._2)(_ ++ _)
    )

  /** Whether `name` matches `pattern`, in which `*` matches any text. */
  def matches(pattern: String, name: String): Boolean =
    pattern.split("\\*", -1).map(java.util.regex.Pattern.quote).mkString(".*").r.matches(name)
}
