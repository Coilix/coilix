package dev.coilix.demo
package workshop

import cats.effect.IO
import dev.coilix.annotation.Bean
import dev.coilix.annotation.ConditionalOnMissingBean
import dev.coilix.annotation.Configuration
import dev.coilix.demo.vehicle.Vin
import dev.coilix.processing.DeadLetterBrowser
import dev.coilix.processing.ProcessorManager
import dev.coilix.processing.WorkerState
import dev.coilix.security.Principal
import dev.coilix.security.RoleCatalog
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

  /** The maintenance of the service bays, which pauses the check-in. */
  @Bean
  def bayMaintenance(processors: ProcessorManager): BayMaintenance = BayMaintenance(processors)

  /** The roles of the workshop staff, so the security model knows them. */
  @Bean
  def workshopRoles(): RoleCatalog = RoleCatalog(WorkshopRole.values.toList)

  /** The service jobs open at the start of the shift. */
  @Bean
  def serviceJobLedger(): IO[ServiceJobLedger] =
    IO.ref(List("WVWZZZ1KZ6W000001 brakes", "TMBJJ7NE8J0000002 oil")).map(ServiceJobLedger(_))

  /** The staff badges: Ann is a mechanic and Bob a foreman. */
  @Bean
  def staffBadges(): StaffBadges =
    StaffBadges(
      Map(
        "badge-ann" -> Principal("staff-1", "ann", realmRoles = Set("mechanic")),
        "badge-bob" -> Principal("staff-2", "bob", realmRoles = Set("foreman"))
      )
    )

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
