package dev.coilix.json
package fleet

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

@Enumerated(ignoreCase = true)
enum Fuel {
  case Petrol
  case Diesel
  @EnumName(value = "electric", aliases = Array("ev")) case Electric
}
