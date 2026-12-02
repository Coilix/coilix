package dev.coilix.processing

import dev.coilix.common.i18n.MessageFilesCheck
import java.util.Locale
import munit.CatsEffectSuite

class ProcessingMessagesTest extends CatsEffectSuite {
  test("the Polish message file of the module matches its messages") {
    MessageFilesCheck.problems(ProcessingMessages, "coilix/messages", List(Locale.forLanguageTag("pl"))).assertEquals(Nil)
  }
}
