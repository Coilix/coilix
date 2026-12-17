package dev.coilix.entity

/**
 * The order of documents by a field. A store always ends the order with the identifier of documents, so that documents with
 * equal values keep one order and no page loses or repeats one.
 */
case class Sort(field: String, order: SortOrder)

/** Orders every store knows. */
object Sort {

  /** The path of the identifier of documents, by which every order ends. */
  val IdField: String = "document.id"

  /** The order of identifiers, which for time-ordered identifiers is the order they were made. */
  val byId: Sort = Sort(IdField, SortOrder.Ascending)

  /** `sorts` ending with the order of identifiers, unless they already end with it. */
  def withIdLast(sorts: List[Sort]): List[Sort] =
    if (sorts.lastOption.exists(_.field == IdField)) sorts else sorts :+ byId
}
