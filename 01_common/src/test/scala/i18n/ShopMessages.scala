package dev.coilix.common
package i18n

import dev.coilix.annotation.Registered
import dev.coilix.common.validation.Person
import dev.coilix.common.validation.Violation

/** A catalog of the tests, listed in the test resources. */
@Registered
object ShopMessages extends MessageCatalog("shop") {

  val closed: MessageText = MessageText("The shop is closed")

  val tooYoung: MessageTemplate[Person] = MessageTemplate[Person]("%s is %s, too young to buy")(_.name, _.age.toString)

  val openJobs: MessageTemplate[Int] = MessageTemplate[Int]("%s open jobs")(_.toString)

  val noName: Violation = Violation("The name is missing")
}
