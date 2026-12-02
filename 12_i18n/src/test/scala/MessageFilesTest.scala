package dev.coilix.i18n

import java.util.Locale
import munit.CatsEffectSuite

final class MessageFilesTest extends CatsEffectSuite {

  private val polish = Locale.forLanguageTag("pl")

  test("reads the files of each language and of no language, a later base name winning") {
    MessageFiles.load(getClass.getClassLoader, List("i18n/shop", "i18n/shop-local"), List(polish, Locale.GERMAN)).map { bundles =>
      assertEquals(bundles.keySet, Set(Locale.ROOT, polish, Locale.GERMAN))
      assertEquals(bundles(polish).text("greeting", None), Some("Witaj {name}"))
      assertEquals(bundles(polish).text("jobs.open", None), Some("{count} zleceń"))
      assertEquals(bundles(Locale.ROOT).text("hours", None), Some("Mon-Fri"))
      assertEquals(bundles(Locale.GERMAN), MessageBundle())
    }
  }

  test("names a file after its base name and language") {
    assertEquals(MessageFiles.fileName("messages", Locale.ROOT), "messages.properties")
    assertEquals(MessageFiles.fileName("messages", Locale.forLanguageTag("pt-BR")), "messages_pt_BR.properties")
  }
}
