package dev.coilix.cluster

import dev.coilix.common.i18n.MessageFilesCheck
import java.util.Locale
import munit.CatsEffectSuite

class ClusterMessagesTest extends CatsEffectSuite {
  test("the Polish message file of the module matches its messages") {
    MessageFilesCheck.problems(ClusterMessages, "coilix/messages", List(Locale.forLanguageTag("pl"))).assertEquals(Nil)
  }
}
