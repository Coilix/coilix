package dev.coilix.entity

import dev.coilix.common.id.Identifier

/**
 * The identifier of an entity, declared by the application as a `@ValueType` value class over the text of the identifier,
 * so that JSON, GraphQL and configuration write it as a string. It names the class and the type of its entity, so that
 * [[dev.coilix.entity.EntityRepository]] reads and changes a document by its identifier alone, and has an
 * [[dev.coilix.common.id.TimeOrderedIdType]] or a [[dev.coilix.common.id.DeterministicIdType]] as its companion:
 *
 * ```scala
 * @ValueType
 * case class OrderId(value: String) extends AnyVal with EntityId {
 *   override type Target = Order
 *   override def entityType: EntityType[Order, OrderId] = Order
 * }
 *
 * object OrderId extends TimeOrderedIdType[OrderId](TypeCode(12))
 * ```
 *
 * The text has the format of [[dev.coilix.common.id.IdCodec]], made by the generators of the companion.
 */
trait EntityId extends Any with Identifier {

  /** The class of the entity of the identifier. */
  type Target <: Entity

  /** The type of the entity of the identifier. */
  def entityType: EntityType[Target, ?]
}

/** Identifiers of entities of a known class. */
object EntityId {

  /** An identifier of an entity of the class `E`. */
  type Of[E] = EntityId { type Target = E }
}
