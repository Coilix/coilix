package dev.coilix.entity

import scala.annotation.targetName

/**
 * A field of documents that queries compare, declared in the companion of an entity by its path in the document, with the
 * type of its values:
 *
 * ```scala
 * object Order extends EntityType[Order, OrderId](OrderId) {
 *   val status: SearchField[OrderStatus] = SearchField("status")
 *   val lineSku: SearchField[String] = SearchField("lines.sku")
 * }
 *
 * Order.status === OrderStatus.Open && Order.lineSku.in(List("A-1", "B-2"))
 * ```
 *
 * @param path
 *   the path of the field, with `.` between nested fields
 */
case class SearchField[A](path: String)(using values: FieldValueOf[A]) {

  /** Documents whose field is `value`. */
  @targetName("is")
  def ===(value: A): Query = Query.Term(path, values(value))

  /** Documents whose field is not `value`. */
  @targetName("isNot")
  def =!=(value: A): Query = Query.not(===(value))

  /** Documents whose field is one of `candidates`. */
  def in(candidates: List[A]): Query = Query.Terms(path, candidates.map(values(_)))

  /** Documents whose field is greater than `value`. */
  @targetName("greater")
  def >(value: A): Query = Query.Range(path, Query.Bounds(greaterThan = Some(values(value))))

  /** Documents whose field is at least `value`. */
  @targetName("atLeast")
  def >=(value: A): Query = Query.Range(path, Query.Bounds(atLeast = Some(values(value))))

  /** Documents whose field is less than `value`. */
  @targetName("less")
  def <(value: A): Query = Query.Range(path, Query.Bounds(lessThan = Some(values(value))))

  /** Documents whose field is at most `value`. */
  @targetName("atMost")
  def <=(value: A): Query = Query.Range(path, Query.Bounds(atMost = Some(values(value))))

  /** Documents with a value in the field. */
  def exists: Query = Query.Exists(path)

  /** Documents whose text field starts with `prefix`. */
  def startsWith(prefix: String): Query = Query.Prefix(path, prefix)

  /** Documents whose analyzed text field matches the words of `text`. */
  def matches(text: String): Query = Query.Match(path, text)

  /** Documents whose analyzed text field has the phrase `text`. */
  def matchesPhrase(text: String): Query = Query.MatchPhrase(path, text)

  /** The ascending order of the field. */
  def ascending: Sort = Sort(path, SortOrder.Ascending)

  /** The descending order of the field. */
  def descending: Sort = Sort(path, SortOrder.Descending)
}
