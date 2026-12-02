package dev.coilix.boot

import dev.coilix.common.i18n.MessageFilesCheck
import java.util.Locale
import munit.CatsEffectSuite

class StartupMessagesTest extends CatsEffectSuite {
  test("the Polish message file of the module matches its messages") {
    MessageFilesCheck.problems(StartupMessages, "coilix/messages", List(Locale.forLanguageTag("pl"))).assertEquals(Nil)
  }
}
