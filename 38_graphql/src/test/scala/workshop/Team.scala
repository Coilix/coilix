package dev.coilix.graphql
package workshop

case class Team(lead: Mechanic, members: List[Mechanic], owner: Option[Owner])

object Team extends GarageObject[Team] {
  override lazy val objectType = ContextObject.derived()
}
