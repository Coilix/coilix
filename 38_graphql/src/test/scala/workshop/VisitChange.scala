package dev.coilix.graphql
package workshop

import dev.coilix.common.edit.EditOption

case class VisitChange(note: EditOption[String] = EditOption.NoEdit, vin: EditOption[Vin], fuels: List[Fuel] = List(Fuel.Petrol))
    derives InputObject
