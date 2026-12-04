package dev.coilix.opentelemetry

import dev.coilix.annotation.Registered
import dev.coilix.context.CoilixModule

/**
 * Adds the beans of [[dev.coilix.opentelemetry.OpenTelemetryConfiguration]]; `coilix.modules.opentelemetry.enabled = false`
 * switches it off.
 */
@Registered(name = "opentelemetry")
object OpenTelemetryModule extends CoilixModule {

  override def components: List[Class[?]] = List(classOf[OpenTelemetryConfiguration])
}
