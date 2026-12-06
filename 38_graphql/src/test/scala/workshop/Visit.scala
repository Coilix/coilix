package dev.coilix.graphql
package workshop

case class Visit(
  vin:     Vin,
  plate:   Plate,
  fuel:    Fuel,
  colour:  Colour,
  owner:   Option[Owner],
  tags:    List[String],
  mileage: Long,
  price:   BigDecimal
) derives InputObject, OutputObject
