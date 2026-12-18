package dev.coilix.entity

import dev.coilix.common.id.IdKind
import dev.coilix.common.id.IdType
import dev.coilix.common.id.TypeCode
import dev.coilix.common.registry.KeyBuilder
import dev.coilix.common.registry.RegisteredObject

/**
 * The description of an entity type, given once in the code as the companion object of the entity, annotated with
 * `@Registered` so that [[dev.coilix.entity.Entities]] finds it:
 *
 * ```scala
 * @ValueType
 * case class OrderId(value: String) extends AnyVal with EntityId {
 *   override type Target = Order
 *   override def entityType: EntityType[Order, OrderId] = Order
 * }
 *
 * object OrderId extends TimeOrderedIdType[OrderId](TypeCode(12))
 *
 * case class Order(id: OrderId, workshop: WorkshopId, lines: List[OrderLine]) extends Entity derives JsonObject {
 *   override type Self = Order
 *   override type Id   = OrderId
 * }
 *
 * @Registered
 * object Order extends EntityType[Order, OrderId](OrderId) {
 *   override lazy val document: EntityDocument[Order] = ElasticsearchDocument.derived[Order]
 *   override def owner(order: Order): Option[AccessNode] = Some(AccessNode(order.workshop.value))
 *   override def partitioning: Partitioning = Partitioning.Month
 * }
 * ```
 *
 * The name of the type, used for its indexes, is its registry key: the simple name of the object in kebab case, such as
 * `service-order`, or the name given in `@Registered`.
 *
 * @param idType
 *   the type of its identifiers, whose type code is unique among the entity types
 * @tparam E
 *   the entity
 * @tparam I
 *   the identifier of the entity
 */
abstract class EntityType[E <: Entity, I <: EntityId.Of[E]](val idType: IdType[I]) {

  /** The name of the type. */
  final def name: String =
    Entities.keyOf(this).getOrElse(EntityType.keys.keyOf(RegisteredObject(getClass.getName, None).simpleName))

  /** Former names of the type, which still lead to it, so that documents stored under a former name are read. */
  def legacyNames: List[String] = Nil

  /** The number of the type in its identifiers. */
  final def typeCode: TypeCode = idType.typeCode

  /** The identifier with the text `value`. */
  final def id(value: String): I = idType(value)

  /** How the entity is written as a document, derived by a store module from the type of the entity. */
  def document: EntityDocument[E]

  /** How the identifiers of the type are made, set by the companion of the identifier; partitioning by time needs time-ordered identifiers. */
  final def idKind: IdKind = idType.kind

  /** Whether documents keep the times, authors and access of [[dev.coilix.entity.DocumentInfo]]. */
  def documentFields: Boolean = true

  /** The node that owns `entity`, or `None` for a document of the whole application. */
  def owner(entity: E): Option[AccessNode] = None

  /** Other nodes that take part in `entity` and see it like its owner. */
  def participants(entity: E): Set[AccessNode] = Set.empty

  /** How documents are split into indexes by time. */
  def partitioning: Partitioning = Partitioning.Single

  /** The cache of documents read by identifier, or `None` to read them from the store every time. */
  def cache: Option[EntityCache] = None

  /** The name of the cluster of the store that keeps the documents. */
  def cluster: String = EntityType.DefaultCluster

  /** Whether `candidate` is this type or one of its former names. */
  final def named(candidate: String): Boolean =
    name == candidate || legacyNames.contains(candidate)

  override def toString: String = s"EntityType($name)"
}

/** The defaults of entity types. */
object EntityType {

  /** The cluster of an entity type that does not name one. */
  val DefaultCluster: String = "default"

  /** How names of entity types are built from the simple names of their objects. */
  val keys: KeyBuilder = KeyBuilder.kebabCase()
}
