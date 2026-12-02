package dev.coilix.common
package i18n

import java.util.Locale
import munit.FunSuite

final class PluralRuleTest extends FunSuite {

  private def forms(language: String, counts: Long*): List[PluralCategory] =
    counts.toList.map(PluralRule.of(Locale.forLanguageTag(language)).category)

  test("Polish has one, few and many forms by the last digits") {
    assertEquals(
      forms("pl", 1, 2, 4, 5, 12, 14, 21, 22, 25, 112, 0, -3),
      List(
        PluralCategory.One,
        PluralCategory.Few,
        PluralCategory.Few,
        PluralCategory.Many,
        PluralCategory.Many,
        PluralCategory.Many,
        PluralCategory.Many,
        PluralCategory.Few,
        PluralCategory.Many,
        PluralCategory.Many,
        PluralCategory.Many,
        PluralCategory.Few
      )
    )
  }

  test("Russian takes the one form for 21 but not for 11") {
    assertEquals(
      forms("ru", 1, 11, 21, 23, 25),
      List(PluralCategory.One, PluralCategory.Many, PluralCategory.One, PluralCategory.Few, PluralCategory.Many)
    )
  }

  test("Czech and Croatian have a few form without many") {
    assertEquals(forms("cs", 1, 3, 5, 22), List(PluralCategory.One, PluralCategory.Few, PluralCategory.Other, PluralCategory.Other))
    assertEquals(forms("hr", 21, 22, 25), List(PluralCategory.One, PluralCategory.Few, PluralCategory.Other))
  }

  test("English and unknown languages tell only one from other numbers, French counts zero as one") {
    assertEquals(forms("en", 0, 1, 2), List(PluralCategory.Other, PluralCategory.One, PluralCategory.Other))
    assertEquals(forms("xx", 1, 7), List(PluralCategory.One, PluralCategory.Other))
    assertEquals(forms("fr", 0, 1, 2), List(PluralCategory.One, PluralCategory.One, PluralCategory.Other))
    assertEquals(forms("ja", 1, 2), List(PluralCategory.Other, PluralCategory.Other))
  }

  test("names each form as in message keys") {
    assertEquals(PluralCategory.values.toList.map(_.tag), List("zero", "one", "two", "few", "many", "other"))
  }
}
