package dev.coilix.demo
package workshop

import cats.effect.IO
import cats.effect.Resource
import cats.syntax.all.*
import dev.coilix.annotation.Bean
import dev.coilix.annotation.Configuration
import dev.coilix.annotation.ShutdownTimeout
import dev.coilix.annotation.Slf4s
import dev.coilix.cache.Cache
import dev.coilix.cache.Caches
import dev.coilix.common.ResourceIO
import dev.coilix.demo.vehicle.Vin

/**
 * Beans of the manufacturer portal made by cats-effect: other beans receive the session and the bulletin, not the effects.
 *
 * The session is opened before the bulletin is downloaded, because the bulletin needs it, and closed after every bean that uses
 * it. Logging out may take at most `workshop.oem-portal.logout-timeout`. The opening is logged inside the `Resource` with
 * `logF[ResourceIO]`, the logger of `@Slf4s` in another effect than `IO`.
 */
@Configuration
@Slf4s
final class PortalConfiguration {

  /** The session at the portal, logged in when the workshop opens and logged out when it closes. */
  @Bean
  @ShutdownTimeout("${workshop.oem-portal.logout-timeout:5s}")
  def portalSession(properties: WorkshopProperties): ResourceIO[PortalSession] =
    logF[ResourceIO].info(s"Opening a session at ${properties.oemPortal.url}") *>
      Resource.make(IO.blocking(PortalSession(properties.oemPortal.url).logIn()))(session => IO.blocking(session.logOut()))

  /** The current recall bulletin, downloaded with the session when the workshop opens. */
  /** The answers of the portal about recalls by vehicle, with the settings of `coilix.caches.recall-answers`. */
  @Bean
  def recallAnswers(caches: Caches): ResourceIO[Cache[Vin, String]] = caches.resource[Vin, String]("recall-answers")

  @Bean
  def recallBulletin(session: PortalSession): IO[RecallBulletin] =
    IO.blocking(RecallBulletin(issue = "2026-11", portal = session.url))
}
