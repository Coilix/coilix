package com.example
package json

import dev.coilix.annotation.ValueType

@ValueType
final case class ParcelId(value: String) {
  require(value.startsWith("P-"), s"A parcel id starts with P-, but is $value")
}
