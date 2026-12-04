package com.example
package translations

import dev.coilix.annotation.Registered
import dev.coilix.common.i18n.MessageCatalog
import dev.coilix.common.i18n.MessageTemplate

@Registered
object GarageMessages extends MessageCatalog("garage") {
  val pickupReady: MessageTemplate[Pickup] =
    MessageTemplate[Pickup]("%s is ready for pickup after %s repairs")(_.plate, _.count.toString)
}
