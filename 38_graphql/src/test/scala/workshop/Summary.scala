package dev.coilix.graphql
package workshop

import sangria.macros.derive.ExcludeFields
import sangria.macros.derive.ObjectTypeDescription

case class Summary(visits: Int, internal: String)

object Summary {
  given OutputObject[Summary] = OutputObject.configured(ObjectTypeDescription("The visits of a day"), ExcludeFields("internal"))
}
