package dev.coilix.web.circe
package bookings

import dev.coilix.annotation.ValueType

@ValueType
case class Slot(hour: Int) {
  require(hour >= 7 && hour <= 18, s"The workshop books hours 7 to 18, not $hour")
}
