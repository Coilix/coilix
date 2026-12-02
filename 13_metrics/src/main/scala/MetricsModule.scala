package dev.coilix.metrics

import dev.coilix.context.CoilixModule

/** Adds the beans of [[dev.coilix.metrics.MetricsConfiguration]]; `coilix.modules.metrics.enabled = false` switches it off. */
final class MetricsModule extends CoilixModule {

  override def name: String = "metrics"

  override def components: List[Class[?]] = List(classOf[MetricsConfiguration])
}
