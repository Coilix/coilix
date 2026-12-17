package dev.coilix.entity

/**
 * An entity: a case class kept as a document of its [[dev.coilix.entity.EntityType]], which it reaches through its
 * identifier, so that [[dev.coilix.entity.EntityRepository]] takes the type from the entity itself. It names its own class
 * and the class of its identifier:
 *
 * ```scala
 * case class Order(id: OrderId, workshop: WorkshopId, lines: List[OrderLine]) extends Entity derives JsonObject {
 *   override type Self = Order
 *   override type Id   = OrderId
 * }
 * ```
 */
trait Entity {

  /** The class of the entity itself. */
  type Self >: this.type <: Entity

  /** The class of the identifier of the entity. */
  type Id <: EntityId.Of[Self]

  /** The identifier of the entity. */
  def id: Id

  /** The type of the entity. */
  final def entityType: EntityType[Self, ?] = id.entityType
}

/** Entities of a known class. */
object Entity {

  /** An entity whose class is `E`, so that its type is an `EntityType[E, ?]`. */
  type Of[E] = Entity { type Self = E }

  /** An entity whose class is `E` and whose identifier is an `I`. */
  type Identified[E, I] = Entity { type Self = E; type Id = I }
}
