package com.example
package translations

import dev.coilix.annotation.Service
import dev.coilix.i18n.Translator

@Service
final class PickupNotice(translator: Translator) {
  def text(plate: String, repairs: Int, acceptLanguage: Option[String]): String =
    translator.translate(
      GarageMessages.pickupReady(Pickup(plate, repairs)),
      acceptLanguage.fold(translator.defaultLocale)(translator.localeOf)
    )
}
