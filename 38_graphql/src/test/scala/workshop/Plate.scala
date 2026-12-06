package dev.coilix.graphql
package workshop

import dev.coilix.annotation.ValueType

@ValueType
case class Plate(value: String) derives InputObject, OutputObject {
  require(value.nonEmpty, "A plate must not be empty")
}
