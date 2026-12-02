package dev.coilix.i18n

import dev.coilix.common.i18n.Message
import dev.coilix.common.validation.StandardViolations
import dev.coilix.i18n.Translator.in
import java.util.Locale
import munit.CatsEffectSuite

final class BundleTranslatorTest extends CatsEffectSuite {

  private val polish = Locale.forLanguageTag("pl")

  private val settings = I18nSettings(locales = List("pl"), bundles = List("i18n/shop", "i18n/shop-local"))

  private val translator = ResourceFunFixture(BundleTranslator.load(settings, getClass.getClassLoader).toResource)

  private def greeting(name: String): Message = Message("greeting", s"Hi $name", Map("name" -> name))

  private def openJobs(count: Int): Message = Message("jobs.open", s"$count open jobs", Map("count" -> count.toString))

  translator.test("translates into the language and falls back to the language without its country") { translator =>
    assertEquals(translator.translate(greeting("Ann"), polish), "Witaj Ann")
    assertEquals(translator.translate(greeting("Ann"), Locale.forLanguageTag("pl-PL")), "Witaj Ann")
    assertEquals(translator.translate(greeting("Ann")), "Hello Ann")
  }

  translator.test("chooses the plural form of the language from the count") { translator =>
    assertEquals(
      List(1, 3, 5, 22).map(count => translator.translate(openJobs(count), polish)),
      List(
        "1 otwarte zlecenie",
        "3 otwarte zlecenia",
        "5 otwartych zleceń",
        "22 otwarte zlecenia"
      )
    )
    assertEquals(List(1, 3).map(count => translator.translate(openJobs(count))), List("1 open job", "3 open jobs"))
  }

  translator.test("falls back to the default language, then to the file without a language, then to the default text") {
    translator =>
      assertEquals(translator.translate(openJobs(2), Locale.GERMAN), "2 open jobs")
      assertEquals(translator.translate(Message("hours", "Weekdays"), polish), "Mon-Fri")
      assertEquals(translator.translate(Message("farewell", "Bye"), polish), "Bye")
  }

  translator.test("chooses the supported language that suits an Accept-Language header") { translator =>
    assertEquals(translator.localeOf("pl-PL,pl;q=0.9,en;q=0.8"), polish)
    assertEquals(translator.localeOf("de-DE,en;q=0.5"), Locale.ENGLISH)
    assertEquals(translator.localeOf("fr"), Locale.ENGLISH)
    assertEquals(translator.localeOf(";;q=x"), Locale.ENGLISH)
  }

  translator.test("translates a violation of Coilix by its code with numbered arguments and with the translator in scope") {
    translator =>
      given Translator = translator
      val violation    = StandardViolations.listTooShort(3)
      assertEquals(violation.text.in(Locale.ENGLISH), "List must have at least 3 elements")
      assertEquals(violation.text.in(polish), "Liczba elementów listy musi wynosić co najmniej 3")
      assertEquals(greeting("Bob").in(polish), "Witaj Bob")
  }

  test("the untranslated translator shows the default texts") {
    assertEquals(Translator.untranslated.translate(greeting("Ann"), polish), "Hi Ann")
    assertEquals(Translator.untranslated.localeOf("pl"), Locale.ENGLISH)
  }
}
