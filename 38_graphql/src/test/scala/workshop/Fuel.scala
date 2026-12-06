package dev.coilix.graphql
package workshop

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

@Enumerated
enum Fuel {
  case Petrol
  case Diesel
  @EnumName("electric") case Electric
}
