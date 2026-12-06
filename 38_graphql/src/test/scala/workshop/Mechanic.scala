package dev.coilix.graphql
package workshop

import sangria.macros.derive.AddFields
import sangria.schema.Field
import sangria.schema.IntType

case class Mechanic(name: String, fuel: Fuel)

object Mechanic extends GarageObject[Mechanic] {
  override lazy val objectType = ContextObject.derived(
    AddFields(Field("visits", IntType, resolve = context => context.ctx.visits.count(_.fuel == context.value.fuel)))
  )
}
