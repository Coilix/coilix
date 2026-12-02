package dev.coilix.web
package metered

import dev.coilix.annotation.Bean
import dev.coilix.annotation.Configuration
import java.util.concurrent.atomic.AtomicReference

/** Replaces the metrics of the metrics module with ones the test reads at `GET /metrics`. */
@Configuration
final class MeteredSetup {

  @Bean
  def recordedMetrics: RecordedMetrics = RecordedMetrics(AtomicReference(Nil))
}
