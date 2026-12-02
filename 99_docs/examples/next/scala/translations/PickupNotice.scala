package com.example
package translations

import dev.coilix.annotation.Service
import dev.coilix.common.i18n.Message
import dev.coilix.i18n.Translator

@Service
final class PickupNotice(translator: Translator) {
  def text(plate: String, repairs: Int, acceptLanguage: Option[String]): String = {
    val ready = Message(
      "pickup.ready",
      s"$plate is ready for pickup after $repairs repairs",
      Map("plate" -> plate, "count" -> repairs.toString)
    )
    translator.translate(ready, acceptLanguage.fold(translator.defaultLocale)(translator.localeOf))
  }
}
