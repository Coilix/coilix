package dev.coilix.testkit
package effects
package services

import dev.coilix.annotation.Bean
import dev.coilix.annotation.Configuration
import dev.coilix.common.ResourceIO

@Configuration
final class KioskConfiguration {

  @Bean
  def kiosk(journal: ServiceJournal): ResourceIO[Kiosk] =
    ResourceIO.lifecycle(Kiosk(journal))
}
