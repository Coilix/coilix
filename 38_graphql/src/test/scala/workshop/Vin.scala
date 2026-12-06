package dev.coilix.graphql
package workshop

import dev.coilix.annotation.ValueType

@ValueType
case class Vin(value: String) {
  require(value.length == 17, s"VIN must have 17 characters, but is $value")
}
