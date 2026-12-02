package dev.coilix.events

import dev.coilix.common.i18n.MessageFilesCheck
import java.util.Locale
import munit.CatsEffectSuite

class EventMessagesTest extends CatsEffectSuite {
  test("the Polish message file of the module matches its messages") {
    MessageFilesCheck.problems(EventMessages, "coilix/messages", List(Locale.forLanguageTag("pl"))).assertEquals(Nil)
  }
}
