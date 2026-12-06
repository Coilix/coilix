package com.example
package graphql

import dev.coilix.graphql.OutputObject
import sangria.macros.derive.ExcludeFields
import sangria.macros.derive.ObjectTypeDescription

final case class Shelf(name: String, books: List[Book], location: String)

object Shelf {
  given OutputObject[Shelf] = OutputObject.configured(ObjectTypeDescription("A shelf of the library"), ExcludeFields("location"))
}
