package dev.coilix.metrics

import cats.effect.IO
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixTestSetup
import io.opentelemetry.api.OpenTelemetry
import munit.CatsEffectSuite

class MetricsModuleTest extends CatsEffectSuite with CoilixIOSuite {
  private val setup = CoilixTestSetup.forPackages("dev.coilix.metrics.nothing")

  coilixTest("records through OpenTelemetry without an SDK when no other module provides one", setup) {
    bean[Metrics].counter("test_calls_total").increment() *> IO {
      assertEquals(bean[OpenTelemetry], OpenTelemetry.noop())
      assertEquals(bean[Metrics], OpenTelemetryMetrics(OpenTelemetry.noop().getMeter(OpenTelemetryMetrics.meterName)))
    }
  }
}
