package com.example
package translations

import dev.coilix.common.i18n.MessageFilesCheck
import java.util.Locale
import munit.CatsEffectSuite

class GarageMessagesTest extends CatsEffectSuite {
  test("the message files of the garage match its messages") {
    MessageFilesCheck
      .problems(GarageMessages, "garage/messages", List(Locale.forLanguageTag("pl"), Locale.ENGLISH))
      .assertEquals(Nil)
  }
}
