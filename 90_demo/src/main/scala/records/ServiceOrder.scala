package dev.coilix.demo
package records

import dev.coilix.annotation.Registered
import dev.coilix.elasticsearch.ElasticsearchDocument
import dev.coilix.entity.AccessNode
import dev.coilix.entity.Analyzer
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityDocument
import dev.coilix.entity.EntityType
import dev.coilix.entity.NotIndexed
import dev.coilix.entity.Query
import dev.coilix.entity.SearchField
import dev.coilix.entity.Text
import dev.coilix.json.JsonObject

/**
 * An order to service a vehicle.
 *
 * @param number
 *   the number on the paper of the order, counted for each workshop
 * @param workshop
 *   the workshop that owns the order
 * @param fleet
 *   the fleet operator of the vehicle, who sees the order too
 * @param complaint
 *   what was reported about the vehicle, searched by its words
 * @param keyTag
 *   the tag on the key of the vehicle, only read by the staff
 */
case class ServiceOrder(
  id:                                          ServiceOrderId,
  number:                                      Long,
  vehicle:                                     VehicleRecordId,
  workshop:                                    String,
  fleet:                                       Option[String],
  @Text @Analyzer(Analyzer.English) complaint: String,
  @NotIndexed keyTag:                          Option[String],
  status:                                      ServiceOrderStatus,
  lines:                                       List[ServiceOrderLine]
) extends VehicleEntry derives JsonObject {
  override type Self = ServiceOrder

  override type Id = ServiceOrderId

  /** The order with one more line. */
  def add(line: ServiceOrderLine): ServiceOrder = copy(lines = lines :+ line)

  /** The order with the vehicle ready. */
  def completed: ServiceOrder = copy(status = ServiceOrderStatus.Completed)

  /** The price of all lines. */
  def total: BigDecimal = lines.map(_.total).sum
}

/** Service orders, which belong to their workshop and are also seen by the fleet operator of the vehicle. */
@Registered
object ServiceOrder extends EntityType[ServiceOrder, ServiceOrderId](ServiceOrderId) {

  /** The number on the paper. */
  val number: SearchField[Long] = SearchField("number")

  /** The vehicle. */
  val vehicle: SearchField[VehicleRecordId] = SearchField("vehicle")

  /** The workshop. */
  val workshop: SearchField[String] = SearchField("workshop")

  /** What was reported about the vehicle. */
  val complaint: SearchField[String] = SearchField("complaint")

  /** How far the order is. */
  val status: SearchField[ServiceOrderStatus] = SearchField("status")

  /** The part of a line, compared inside one line by [[dev.coilix.demo.records.ServiceOrder$.withPart]]. */
  val part: SearchField[String] = SearchField("lines.part")

  /** The quantity of a line, compared inside one line by [[dev.coilix.demo.records.ServiceOrder$.withPart]]. */
  val quantity: SearchField[Int] = SearchField("lines.quantity")

  override lazy val document: EntityDocument[ServiceOrder] = ElasticsearchDocument.derived[ServiceOrder]

  override def owner(order: ServiceOrder): Option[AccessNode] = Some(AccessNode(order.workshop))

  override def participants(order: ServiceOrder): Set[AccessNode] = order.fleet.map(AccessNode(_)).toSet

  /** Open orders of `workshop`. */
  def openIn(workshop: String): Query = this.workshop === workshop && status === ServiceOrderStatus.Open

  /** Orders with a line of at least `pieces` of `part`. */
  def withPart(part: String, pieces: Int): Query = Query.Nested("lines", this.part === part && quantity >= pieces)
}
