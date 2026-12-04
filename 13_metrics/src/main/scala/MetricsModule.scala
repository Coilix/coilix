package dev.coilix.metrics

import dev.coilix.annotation.Registered
import dev.coilix.context.CoilixModule

/** Adds the beans of [[dev.coilix.metrics.MetricsConfiguration]]; `coilix.modules.metrics.enabled = false` switches it off. */
@Registered
object MetricsModule extends CoilixModule {

  override def components: List[Class[?]] = List(classOf[MetricsConfiguration])
}
