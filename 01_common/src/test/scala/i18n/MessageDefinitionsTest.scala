package dev.coilix.common
package i18n

import dev.coilix.common.validation.Person
import dev.coilix.common.validation.Violation

class MessageDefinitionsTest extends munit.FunSuite {

  private val plainText = MessageText("Plain text")

  test("takes the keys from the names of the vals after the prefix of the catalog") {
    assertEquals(ShopMessages.definitions.map(_.key), List("shop.closed", "shop.no.name", "shop.open.jobs", "shop.too.young"))
    assertEquals(plainText.key, "plain.text")
  }

  test("names the placeholders after the fields the functions read, or after their positions") {
    assertEquals(ShopMessages.tooYoung.template, "{name} is {age}, too young to buy")
    assertEquals(ShopMessages.openJobs.template, "{0} open jobs")
    assertEquals(
      ShopMessages.tooYoung(Person("Ann", 15)),
      Message("shop.too.young", "Ann is 15, too young to buy", Map("name" -> "Ann", "age" -> "15"))
    )
    assertEquals(ShopMessages.closed.message, Message("shop.closed", "The shop is closed"))
  }

  test("a violation in a catalog has the prefix of the catalog in its code") {
    assertEquals(ShopMessages.noName, Violation("shop.no.name", "The name is missing"))
  }

  test("compilation fails for a different number of placeholders and functions") {
    val errors = compileErrors("""val bad = MessageTemplate[Person]("%s and %s")(_.name)""")
    assert(errors.contains("Message template '%s and %s' has 2 placeholders, but 1 arguments"), errors)
  }

  test("compilation fails for two functions that read the same field") {
    val errors = compileErrors("""val bad = MessageTemplate[Person]("%s and %s")(_.name, _.name.trim)""")
    assert(errors.contains("reads the field name in two different arguments"), errors)
  }

  test("compilation fails for a text with % or a definition outside a val") {
    assert(compileErrors("""val bad = MessageText("100%")""").contains("use MessageTemplate"))
    assert(compileErrors("""def bad = MessageText("Wrong")""").contains("must be assigned directly to a val"))
  }

  test("the constructor rejects a different number of placeholders and arguments") {
    val error =
      intercept[IllegalArgumentException](MessageTemplate[Int]("bad", "%s and %s", List(MessageArgument("0", _.toString))))
    assert(error.getMessage.contains("has 2 placeholders, but 1 arguments"), error.getMessage)
  }
}
