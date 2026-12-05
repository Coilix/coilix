package dev.coilix.cqrs

import dev.coilix.annotation.Bean
import dev.coilix.annotation.Configuration
import dev.coilix.config.Environment
import dev.coilix.metrics.Metrics

/**
 * The beans of the CQRS module: `cqrsSettings` from `coilix.cqrs`, `cqrsInstruments` and the `commandBus` over the
 * [[dev.coilix.cqrs.CommandLine]] beans of the application.
 */
@Configuration
final class CqrsConfiguration {

  /** The settings of the command line. */
  @Bean
  def cqrsSettings(environment: Option[Environment]): CqrsSettings =
    environment.fold(CqrsSettings())(CqrsSettings.from)

  /** The metrics of the command line. */
  @Bean
  def cqrsInstruments(metrics: Metrics): CqrsInstruments = CqrsInstruments(metrics)

  /** The command bus over the command lines of the context. */
  @Bean
  def commandBus(lines: List[AnyCommandLine], settings: CqrsSettings, instruments: CqrsInstruments): DefaultCommandBus =
    DefaultCommandBus(lines, settings, instruments)
}
