package dev.coilix.json
package fleet

import dev.coilix.common.edit.EditOption

case class Car(
  vin:     Vin,
  fuel:    Fuel,
  colour:  Colour,
  owner:   Option[Owner],
  tags:    List[String],
  mileage: Map[String, Int],
  note:    EditOption[String]
) derives JsonObject
