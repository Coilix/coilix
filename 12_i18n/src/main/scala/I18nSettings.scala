package dev.coilix.i18n

import dev.coilix.config.Environment
import java.util.Locale

/**
 * The settings of the i18n module under `coilix.i18n`.
 *
 * @param defaultLocale
 *   the language of texts when the reader's language is not known, as a language tag such as `en` or `pl-PL`
 * @param locales
 *   the other languages the application supports
 * @param bundles
 *   the base names of the message files of the application, such as `messages` for `messages_pl.properties`; a later one
 *   replaces the texts of an earlier one, and all of them replace the texts of Coilix
 */
case class I18nSettings(defaultLocale: String = "en", locales: List[String] = Nil, bundles: List[String] = List("messages")) {

  /** The default language. */
  def defaultLanguage: Locale = I18nSettings.localeOf(defaultLocale)

  /** The supported languages, the default one first. */
  def supportedLocales: List[Locale] = (defaultLocale :: locales).map(I18nSettings.localeOf).distinct

  /** The base names of all message files to read: those of Coilix, then those of the application. */
  def baseNames: List[String] = (I18nSettings.coilixMessages :: bundles).distinct
}

/** Reads [[dev.coilix.i18n.I18nSettings]] from the configuration. */
object I18nSettings {

  /** The section of the settings, `coilix.i18n`. */
  val path: String = "coilix.i18n"

  /** The base name of the message files of Coilix and its modules, `coilix/messages`. */
  val coilixMessages: String = "coilix/messages"

  /** The settings in `environment`, or the defaults: English only, with the files `messages*.properties`. */
  def from(environment: Environment): I18nSettings =
    environment.get[I18nSettings](path).getOrElse(I18nSettings())

  private def localeOf(tag: String): Locale = Locale.forLanguageTag(tag.trim.replace('_', '-'))
}
