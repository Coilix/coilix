package dev.coilix.common
package i18n

import dev.coilix.common.validation.StandardViolations
import java.util.Locale
import munit.CatsEffectSuite

class CommonMessagesTest extends CatsEffectSuite {
  test("the Polish message file of the module matches its messages") {
    MessageFilesCheck.problems(StandardViolations, "coilix/messages", List(Locale.forLanguageTag("pl"))).assertEquals(Nil)
  }
}
