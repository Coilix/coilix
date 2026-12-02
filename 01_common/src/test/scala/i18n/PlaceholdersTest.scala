package dev.coilix.common
package i18n

import munit.FunSuite

final class PlaceholdersTest extends FunSuite {

  test("fills named and numbered placeholders") {
    assertEquals(
      Placeholders.render(
        "{0} waits for { plate } since {since}",
        Map("0" -> "Brake job", "plate" -> "KR 1234", "since" -> "9:00")
      ),
      "Brake job waits for KR 1234 since 9:00"
    )
  }

  test("keeps a placeholder without a value and inserts values literally") {
    assertEquals(Placeholders.render("{price} for {item}", Map("price" -> "$5 \\ net")), "$5 \\ net for {item}")
  }

  test("leaves text without placeholders as it is") {
    assertEquals(Placeholders.render("Closed {", Map("x" -> "y")), "Closed {")
  }
}
