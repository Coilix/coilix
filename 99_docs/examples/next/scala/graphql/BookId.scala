package com.example
package graphql

import dev.coilix.annotation.ValueType

@ValueType
final case class BookId(value: String) {
  require(value.startsWith("B-"), s"A book id starts with B-, but is $value")
}
