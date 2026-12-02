package dev.coilix.demo

import dev.coilix.common.i18n.MessageFilesCheck
import dev.coilix.demo.workshop.WorkshopMessages
import java.util.Locale
import munit.CatsEffectSuite

final class DemoMessagesTest extends CatsEffectSuite {

  test("the message files of the workshop match its messages in Polish and English") {
    MessageFilesCheck.problems(WorkshopMessages, "messages", List(Locale.forLanguageTag("pl"), Locale.ENGLISH)).assertEquals(Nil)
  }
}
