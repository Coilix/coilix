package dev.coilix.common
package i18n

import java.util.Locale

/**
 * Chooses the plural form of a language for a whole number.
 *
 * ```scala
 * PluralRule.of(Locale.forLanguageTag("pl")).category(3)  // PluralCategory.Few
 * ```
 *
 * @param categories
 *   the forms the rule chooses from, which a message file of the language gives for a message with a number
 * @param choose
 *   the form of a whole number that is not negative
 */
case class PluralRule(categories: List[PluralCategory], choose: Long => PluralCategory) {

  /** The form of `count`; negative numbers take the form of their absolute value. */
  def category(count: Long): PluralCategory = choose(count.abs)
}

/** The plural rules of the languages Coilix knows, after the Unicode CLDR for whole numbers. */
object PluralRule {

  /** English, German and other languages with a form for one and a form for other numbers. */
  val oneOther: PluralRule =
    PluralRule(List(PluralCategory.One, PluralCategory.Other), n => if (n == 1) PluralCategory.One else PluralCategory.Other)

  /** French and Portuguese, where zero takes the form of one. */
  val zeroOrOne: PluralRule =
    PluralRule(List(PluralCategory.One, PluralCategory.Other), n => if (n <= 1) PluralCategory.One else PluralCategory.Other)

  /** Languages without plural forms, such as Chinese and Japanese. */
  val single: PluralRule = PluralRule(List(PluralCategory.Other), _ => PluralCategory.Other)

  /** Polish: one, few for 2–4 except 12–14 at the end, many for the rest. */
  val polish: PluralRule =
    PluralRule(List(PluralCategory.One, PluralCategory.Few, PluralCategory.Many), n => slavic(n, n == 1, PluralCategory.Many))

  /** Czech and Slovak: one, few for 2–4, other for the rest. */
  val czech: PluralRule =
    PluralRule(
      List(PluralCategory.One, PluralCategory.Few, PluralCategory.Other),
      n => if (n == 1) PluralCategory.One else if (n >= 2 && n <= 4) PluralCategory.Few else PluralCategory.Other
    )

  /** Russian, Ukrainian and Belarusian: one for numbers ending in 1 except 11, few, many. */
  val eastSlavic: PluralRule =
    PluralRule(List(PluralCategory.One, PluralCategory.Few, PluralCategory.Many), n => slavic(n, oneEnding(n), PluralCategory.Many))

  /** Croatian, Serbian and Bosnian: one for numbers ending in 1 except 11, few, other. */
  val southSlavic: PluralRule =
    PluralRule(
      List(PluralCategory.One, PluralCategory.Few, PluralCategory.Other),
      n => slavic(n, oneEnding(n), PluralCategory.Other)
    )

  /** The rule of the language of `locale`, or [[oneOther]] for a language Coilix does not know. */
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

  private def slavic(n: Long, one: Boolean, rest: PluralCategory): PluralCategory =
    if (one) PluralCategory.One else if (fewEnding(n)) PluralCategory.Few else rest

  private def oneEnding(n: Long): Boolean = n % 10 == 1 && n % 100 != 11

  private def fewEnding(n: Long): Boolean = n % 10 >= 2 && n % 10 <= 4 && !(n % 100 >= 12 && n % 100 <= 14)
}
