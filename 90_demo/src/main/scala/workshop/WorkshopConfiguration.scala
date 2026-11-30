package dev.coilix.demo
package workshop

import cats.effect.IO
import dev.coilix.annotation.Bean
import dev.coilix.annotation.ConditionalOnMissingBean
import dev.coilix.annotation.Configuration
import dev.coilix.demo.vehicle.Vin
import dev.coilix.processing.DeadLetterBrowser
import dev.coilix.processing.WorkerState
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.time.Clock

/** Beans that need more than a constructor: the signing key, the clock, the diagnostic station and the processor watch. */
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

  /** The board of fault scans with nothing posted yet. */
  @Bean
  def faultSummaryBoard(): IO[FaultSummaryBoard] = IO.ref(List.empty[FaultSummary]).map(FaultSummaryBoard(_))

  /** The registry of the manufacturer with nothing uploaded yet. */
  @Bean
  def fleetRegistry(): IO[FleetRegistry] = IO.ref(List.empty[List[Vin]]).map(FleetRegistry(_))

  /** The warranty desk with no claim approved yet, reading rejected claims from the dead letters of the processors. */
  @Bean
  def warrantyDesk(deadLetters: DeadLetterBrowser): IO[WarrantyDesk] =
    IO.ref(List.empty[String]).map(WarrantyDesk(_, deadLetters))

  /** The watch of the background processors with no shard state seen yet. */
  @Bean
  def processorWatch(): IO[ProcessorWatch] = IO.ref(Map.empty[String, WorkerState]).map(ProcessorWatch(_))
}
