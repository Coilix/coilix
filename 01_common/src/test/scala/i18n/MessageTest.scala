package dev.coilix.common
package i18n

import dev.coilix.common.validation.StandardViolations
import munit.FunSuite

final class MessageTest extends FunSuite {

  test("shows its default text and takes more arguments") {
    val message = Message("jobs.open", "3 open jobs", Map("count" -> "3")).withArgument("board", "north")
    assertEquals(message.toString, "3 open jobs")
    assertEquals(message.arguments, Map("count" -> "3", "board" -> "north"))
  }

  test("a violation becomes a message with its code as the key and its arguments") {
    assertEquals(
      StandardViolations.listTooLong(2).text,
      Message("coilix.validation.list.too.long", "List must have at most 2 elements", Map("0" -> "2"))
    )
  }
}
