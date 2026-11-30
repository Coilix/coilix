package dev.coilix.demo
package workshop

import cats.effect.IO
import dev.coilix.annotation.Bean
import dev.coilix.annotation.ConditionalOnMissingBean
import dev.coilix.annotation.Configuration
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.time.Clock

/** Beans that need more than a constructor: the signing key of the workshop, the clock and the diagnostic station. */
@Configuration
final class WorkshopConfiguration {

  /** A new Ed25519 key pair for each start. A real workshop would load it from a hardware security module. */
  @Bean
  def workshopKeys(): KeyPair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()

  /** The clock for token times. `@ConditionalOnMissingBean` lets a test or another module bring its own clock instead. */
  @Bean
  @ConditionalOnMissingBean
  def clock(): Clock = Clock.systemUTC()

  /** The diagnostic station with its state made in `IO`; Coilix then starts it as a `ServiceLifecycle`. */
  @Bean
  def diagnosticStation(): IO[DiagnosticStation] = IO.ref(false).map(DiagnosticStation(_))
}
