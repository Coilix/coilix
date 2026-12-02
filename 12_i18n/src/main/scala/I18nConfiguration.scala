package dev.coilix.i18n

import cats.effect.IO
import dev.coilix.annotation.Bean
import dev.coilix.annotation.ConditionalOnMissingBean
import dev.coilix.annotation.Configuration
import dev.coilix.config.Environment

/** The beans of the i18n module: its settings and the translator built from the message files. */
@Configuration
final class I18nConfiguration {

  /** The settings under `coilix.i18n`, or the defaults without a configuration. */
  @Bean
  def i18nSettings(environment: Option[Environment]): I18nSettings =
    environment.fold(I18nSettings())(I18nSettings.from)

  /** The translator from the message files of Coilix and of the application, unless the application has its own. */
  @Bean
  @ConditionalOnMissingBean(Array(classOf[Translator]))
  def translator(settings: I18nSettings): IO[BundleTranslator] =
    BundleTranslator.load(settings, Thread.currentThread().getContextClassLoader)
}
