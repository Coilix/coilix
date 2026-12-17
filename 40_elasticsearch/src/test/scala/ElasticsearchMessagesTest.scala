package dev.coilix.elasticsearch

import dev.coilix.common.i18n.MessageFilesCheck
import java.util.Locale
import munit.CatsEffectSuite

final class ElasticsearchMessagesTest extends CatsEffectSuite {

  test("the Polish message file of the module matches its messages") {
    MessageFilesCheck.problems(ElasticsearchMessages, "coilix/messages", List(Locale.forLanguageTag("pl"))).assertEquals(Nil)
  }
}
