package com.example
package cqrs

import dev.coilix.annotation.Registered
import dev.coilix.common.i18n.MessageCatalog
import dev.coilix.common.i18n.MessageText
import dev.coilix.common.validation.Violation

@Registered
object LibraryMessages extends MessageCatalog("library") {

  val noTitle: Violation = Violation("A book needs a title")

  val lent: MessageText = MessageText("The book is lent")
}
