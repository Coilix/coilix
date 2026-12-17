package dev.coilix.entity

/**
 * How an entity is written as a document: its JSON and the description of its fields, from which a store builds the
 * mapping of its index. A store module derives it from the type of the entity, such as
 * `ElasticsearchDocument.derived[Order]` of the `elasticsearch` module.
 */
trait EntityDocument[E] {

  /** The JSON object of `entity`, as text. */
  def write(entity: E): String

  /** The entity of a JSON object, or why it cannot be read. */
  def read(json: String): Either[String, E]

  /** The fields of the entity, without the fields Coilix adds to every document. */
  def fields: List[DocumentField]
}
