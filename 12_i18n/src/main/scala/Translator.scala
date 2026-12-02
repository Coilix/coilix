package dev.coilix.i18n

import dev.coilix.common.i18n.Message
import java.util.Locale

/**
 * Shows [[dev.coilix.common.i18n.Message]]s in the languages of the application. The i18n module adds one built from the
 * message files on the classpath, and a bean of this type replaces it.
 *
 * ```scala
 * case class PickupNotice(translator: Translator) {
 *   def text(plate: String, language: Option[String]): String =
 *     translator.translate(
 *       Message("pickup.ready", s"$plate is ready for pickup", Map("plate" -> plate)),
 *       language.fold(translator.defaultLocale)(translator.localeOf)
 *     )
 * }
 * ```
 */
trait Translator {

  /** The language of texts when the reader's language is not known or not supported. */
  def defaultLocale: Locale

  /** The languages the application supports, the default one first. */
  def locales: List[Locale]

  /**
   * The text of `message` in `locale`. A missing translation falls back to the language without its country, then to the
   * default language, then to the file without a language, and last to the default text of the message.
   */
  def translate(message: Message, locale: Locale): String

  /** The text of `message` in the default language. */
  def translate(message: Message): String = translate(message, defaultLocale)

  /**
   * The supported language that suits an `Accept-Language` header best, such as `pl` for `pl-PL,pl;q=0.9,en;q=0.8`, or the
   * default language when none suits or the header cannot be read.
   */
  def localeOf(acceptLanguage: String): Locale
}

/** Translators that need no message files, and the concise way to translate with a translator in scope. */
object Translator {

  /** A translator without translations: every message shows its default text, in English. */
  val untranslated: Translator = BundleTranslator(Locale.ENGLISH, List(Locale.ENGLISH), Map.empty)

  extension (message: Message) {

    /** The text of this message in `locale`, by the translator in scope. */
    def in(locale: Locale)(using translator: Translator): String = translator.translate(message, locale)
  }
}
