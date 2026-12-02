package dev.coilix.i18n

import cats.effect.IO
import dev.coilix.common.i18n.Message
import dev.coilix.common.i18n.Placeholders
import dev.coilix.common.i18n.PluralCategory
import dev.coilix.common.i18n.PluralRule
import java.util.Locale
import scala.jdk.CollectionConverters.*
import scala.util.Try

/**
 * The default [[dev.coilix.i18n.Translator]]: texts read from message files once, at startup, and kept in memory.
 *
 * @param defaultLocale
 *   the language of texts when the reader's language is not known
 * @param locales
 *   the supported languages, the default one first
 * @param bundles
 *   the texts of each language; [[java.util.Locale.ROOT]] holds the files without a language
 */
case class BundleTranslator(defaultLocale: Locale, locales: List[Locale], bundles: Map[Locale, MessageBundle])
    extends Translator {

  override def translate(message: Message, locale: Locale): String = {
    val count = message.arguments.get("count").flatMap(_.trim.toLongOption)
    fallbacks(locale)
      .collectFirst(Function.unlift(candidate => textIn(candidate, message.key, count)))
      .fold(message.default)(Placeholders.render(_, message.arguments))
  }

  override def localeOf(acceptLanguage: String): Locale =
    Try(Locale.LanguageRange.parse(acceptLanguage)).toOption
      .flatMap(ranges => Option(Locale.lookup(ranges, locales.asJava)))
      .getOrElse(defaultLocale)

  private def fallbacks(locale: Locale): List[Locale] =
    List(locale, Locale.forLanguageTag(locale.getLanguage), defaultLocale, Locale.ROOT).distinct

  private def textIn(locale: Locale, key: String, count: Option[Long]): Option[String] = {
    val rule = PluralRule.of(if (locale == Locale.ROOT) defaultLocale else locale)
    bundles.get(locale).flatMap(_.text(key, count.map(rule.category)))
  }
}

/** Builds the translator of the i18n module from the message files on the classpath. */
object BundleTranslator {

  /**
   * Reads the message files of `settings` through `classLoader` and keeps their texts: those of each supported language and
   * of the same language without its country, such as `pl` for `pl-PL`.
   */
  def load(settings: I18nSettings, classLoader: ClassLoader): IO[BundleTranslator] = {
    val languages = settings.supportedLocales.flatMap(locale => List(locale, Locale.forLanguageTag(locale.getLanguage))).distinct
    MessageFiles
      .load(classLoader, settings.baseNames, languages)
      .map(BundleTranslator(settings.defaultLanguage, settings.supportedLocales, _))
  }
}
