package dev.coilix.entity

import dev.coilix.common.i18n.MessageFilesCheck
import java.util.Locale
import munit.CatsEffectSuite

class EntityMessagesTest extends CatsEffectSuite {
  test("the Polish message file of the module matches its messages") {
    MessageFilesCheck.problems(EntityMessages, "coilix/messages", List(Locale.forLanguageTag("pl"))).assertEquals(Nil)
  }
}
