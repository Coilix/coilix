package dev.coilix.i18n

import dev.coilix.common.i18n.PluralCategory
import munit.FunSuite

final class MessageBundleTest extends FunSuite {

  private val bundle =
    MessageBundle(Map("jobs[one]" -> "one job", "jobs[other]" -> "{count} jobs", "title" -> "Board", "parts" -> "{count} parts"))

  test("takes the form of the plural category, then the other form, then the plain text") {
    assertEquals(bundle.text("jobs", Some(PluralCategory.One)), Some("one job"))
    assertEquals(bundle.text("jobs", Some(PluralCategory.Few)), Some("{count} jobs"))
    assertEquals(bundle.text("parts", Some(PluralCategory.Many)), Some("{count} parts"))
    assertEquals(bundle.text("title", None), Some("Board"))
    assertEquals(bundle.text("missing", Some(PluralCategory.One)), None)
  }

  test("a text without a number does not take a plural form") {
    assertEquals(bundle.text("jobs", None), None)
  }

  test("joins bundles with the later texts winning and lists keys without their forms") {
    val joined = bundle ++ MessageBundle(Map("title" -> "Tablica"))
    assertEquals(joined.text("title", None), Some("Tablica"))
    assertEquals(joined.keys, Set("jobs", "title", "parts"))
  }
}
