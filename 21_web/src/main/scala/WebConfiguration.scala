package dev.coilix.web

import cats.effect.IO
import cats.effect.Resource
import dev.coilix.annotation.Bean
import dev.coilix.annotation.Configuration
import dev.coilix.common.ResourceIO
import dev.coilix.config.Environment

/** The beans of the web module: `webSettings`, `webReadiness` and `webServer`, which serves the controllers. */
@Configuration
final class WebConfiguration {

  /** The settings under `coilix.web`, or the defaults in a context without an environment. */
  @Bean
  def webSettings(environment: Option[Environment]): WebSettings = environment.fold(WebSettings())(WebSettings.from)

  /** The readiness of the web server in the health of the application. */
  @Bean
  def webReadiness(): IO[WebReadiness] = IO.ref(false).map(WebReadiness(_))

  /** The server of the endpoints and of management, stopped at the latest when the context closes. */
  @Bean
  def webServer(settings: WebSettings, readiness: WebReadiness): ResourceIO[WebServer] =
    Resource.make(WebServer.create(settings, readiness))(_.stop)
}
