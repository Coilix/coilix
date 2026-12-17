package dev.coilix.entity

import scala.annotation.targetName

/**
 * A query of documents, as data that a store translates to its own language. Queries are built from
 * [[dev.coilix.entity.SearchField]]s and combined with `&&`, `||` and `!`; [[dev.coilix.entity.Query.Native]] passes a
 * query of the store as it is.
 */
enum Query {

  /** Every document. */
  case All

  /** Documents whose field is the value. */
  case Term(field: String, value: FieldValue)

  /** Documents whose field is one of the values. */
  case Terms(field: String, values: List[FieldValue])

  /** Documents whose field is within the bounds. */
  case Range(field: String, bounds: Query.Bounds)

  /** Documents with a value in the field. */
  case Exists(field: String)

  /** Documents whose text field starts with the prefix. */
  case Prefix(field: String, prefix: String)

  /** Documents whose text field matches the pattern, with `*` for any characters and `?` for one. */
  case Wildcard(field: String, pattern: String)

  /** Documents whose analyzed text field matches the words of the text. */
  case Match(field: String, text: String)

  /** Documents whose analyzed text field has the phrase. */
  case MatchPhrase(field: String, text: String)

  /** Documents with one of the identifiers. */
  case Ids(values: List[String])

  /** Documents with an element of the nested list at `path` that matches the query on its own. */
  case Nested(path: String, query: Query)

  /**
   * Documents matching every query of `must` and `filter`, none of `mustNot` and at least `minimumShouldMatch` of `should`.
   */
  case Bool(
    must:               List[Query] = Nil,
    filter:             List[Query] = Nil,
    should:             List[Query] = Nil,
    mustNot:            List[Query] = Nil,
    minimumShouldMatch: Option[Int] = None
  )

  /** A query in the language of the store, such as JSON of Elasticsearch, passed as it is. */
  case Native(source: String)

  /** Documents matching both queries. */
  @targetName("and")
  def &&(other: Query): Query = Query.Bool(filter = List(this, other))

  /** Documents matching either query. */
  @targetName("or")
  def ||(other: Query): Query = Query.Bool(should = List(this, other), minimumShouldMatch = Some(1))

  /** Documents not matching the query. */
  def unary_! : Query = Query.not(this)
}

/** Helpers of queries. */
object Query {

  /**
   * The bounds of a range; a missing bound is open.
   *
   * @param greaterThan
   *   values must be greater than this
   * @param atLeast
   *   values must be greater than or equal to this
   * @param lessThan
   *   values must be less than this
   * @param atMost
   *   values must be less than or equal to this
   */
  case class Bounds(
    greaterThan: Option[FieldValue] = None,
    atLeast:     Option[FieldValue] = None,
    lessThan:    Option[FieldValue] = None,
    atMost:      Option[FieldValue] = None
  )

  /** Documents not matching `query`. */
  def not(query: Query): Query = Bool(mustNot = List(query))

  /** Documents matching every query, or every document for none. */
  def allOf(queries: List[Query]): Query = if (queries.isEmpty) All else Bool(filter = queries)

  /** Documents matching any of the queries; no document for none. */
  def anyOf(queries: List[Query]): Query = Bool(should = queries, minimumShouldMatch = Some(1))
}
