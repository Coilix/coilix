package dev.coilix.i18n

import java.util.Locale

/**
 * Chooses the plural form of a language for a whole number.
 *
 * ```scala
 * PluralRule.of(Locale.forLanguageTag("pl")).category(3)  // PluralCategory.Few
 * ```
 */
trait PluralRule {

  /** The form of `count`; negative numbers take the form of their absolute value. */
  def category(count: Long): PluralCategory
}

/** The plural rules of the languages Coilix knows, after the Unicode CLDR for whole numbers. */
object PluralRule {

  /** One for `1` and the general form for any other number, as in English and German. */
  val oneOther: PluralRule = count => if (count.abs == 1) PluralCategory.One else PluralCategory.Other

  /** One for `0` and `1`, as in French and Portuguese. */
  val zeroOrOne: PluralRule = count => if (count.abs <= 1) PluralCategory.One else PluralCategory.Other

  /** A single form for every number, as in Chinese and Japanese. */
  val single: PluralRule = _ => PluralCategory.Other

  /** The rule of Polish: `1 zlecenie`, `2 zlecenia`, `5 zleceń`, `22 zlecenia`. */
  val polish: PluralRule = count => {
    val n = count.abs
    if (n == 1) PluralCategory.One else if (fewEnding(n)) PluralCategory.Few else PluralCategory.Many
  }

  /** The rule of Czech and Slovak: one for `1`, a few for `2` to `4`. */
  val czech: PluralRule = count => {
    val n = count.abs
    if (n == 1) PluralCategory.One else if (n >= 2 && n <= 4) PluralCategory.Few else PluralCategory.Other
  }

  /** The rule of Russian, Ukrainian and Belarusian: endings in `1`, in `2` to `4`, and the rest. */
  val eastSlavic: PluralRule = count => {
    val n = count.abs
    if (oneEnding(n)) PluralCategory.One else if (fewEnding(n)) PluralCategory.Few else PluralCategory.Many
  }

  /** The rule of Croatian, Serbian and Bosnian: endings in `1` and in `2` to `4`. */
  val southSlavic: PluralRule = count => {
    val n = count.abs
    if (oneEnding(n)) PluralCategory.One else if (fewEnding(n)) PluralCategory.Few else PluralCategory.Other
  }

  /** The rule of the language of `locale`, or [[dev.coilix.i18n.PluralRule.oneOther]] for a language Coilix does not know. */
  def of(locale: Locale): PluralRule =
    locale.getLanguage match {
      case "pl"                                           => polish
      case "cs" | "sk"                                    => czech
      case "ru" | "uk" | "be"                             => eastSlavic
      case "hr" | "sr" | "bs"                             => southSlavic
      case "fr" | "pt"                                    => zeroOrOne
      case "zh" | "ja" | "ko" | "vi" | "th" | "id" | "ms" => single
      case _                                              => oneOther
    }

  private def oneEnding(n: Long): Boolean = n % 10 == 1 && n % 100 != 11

  private def fewEnding(n: Long): Boolean = n % 10 >= 2 && n % 10 <= 4 && !(n % 100 >= 12 && n % 100 <= 14)
}
