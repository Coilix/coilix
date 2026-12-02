package dev.coilix.opentelemetry

import cats.effect.IO
import dev.coilix.common.unrecognized.UnrecognizedValue
import dev.coilix.common.unrecognized.UnrecognizedValues
import dev.coilix.metrics.Metrics
import dev.coilix.metrics.MetricsExposition
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixTestSetup
import io.opentelemetry.api.OpenTelemetry
import io.opentelemetry.sdk.OpenTelemetrySdk
import munit.CatsEffectSuite

class OpenTelemetryModuleTest extends CatsEffectSuite with CoilixIOSuite {
  private val setup = CoilixTestSetup.forPackages("dev.coilix.opentelemetry.nothing")

  coilixTest("replaces OpenTelemetry without an SDK and exposes the metrics of the application and of Coilix", setup) {
    for {
      _    <- bean[Metrics].counter("test_jobs_total", "Jobs").increment("kind" -> "nightly")
      _    <- IO(UnrecognizedValues.report(UnrecognizedValue("ModuleChannel", "pigeon", "the test")))
      text <- bean[MetricsExposition].render
    } yield {
      assert(bean[OpenTelemetry].isInstanceOf[OpenTelemetrySdk])
      assert(text.contains("test_jobs_total{kind=\"nightly\"} 1\n"), text)
      assert(text.contains("coilix_unrecognized_values_total{kind=\"ModuleChannel\",value=\"pigeon\"} 1\n"), text)
    }
  }
}
