package dev.coilix.elasticsearch

import dev.coilix.entity.Cursor
import dev.coilix.entity.FieldValue
import dev.coilix.entity.Query
import dev.coilix.entity.Sort
import dev.coilix.entity.SortOrder
import io.circe.Json
import io.circe.parser.parse
import java.nio.charset.StandardCharsets
import java.util.Base64

/** Writes queries, sorts and cursors as the JSON of the query DSL of Elasticsearch. */
object QueryJson {

  /** The JSON of `query`; a native query is parsed as it is, or matches nothing when it is not JSON. */
  def query(query: Query): Json =
    query match {
      case Query.All                      => Json.obj("match_all" -> Json.obj())
      case Query.Term(field, value)       => single("term", field, valueOf(value))
      case Query.Terms(field, values)     => single("terms", field, Json.fromValues(values.map(valueOf)))
      case Query.Range(field, bounds)     => single("range", field, rangeOf(bounds))
      case Query.Exists(field)            => Json.obj("exists" -> Json.obj("field" -> Json.fromString(field)))
      case Query.Prefix(field, prefix)    => single("prefix", field, Json.fromString(prefix))
      case Query.Wildcard(field, pattern) => single("wildcard", field, Json.fromString(pattern))
      case Query.Match(field, text)       => single("match", field, Json.fromString(text))
      case Query.MatchPhrase(field, text) => single("match_phrase", field, Json.fromString(text))
      case Query.Ids(values)              => Json.obj("ids" -> Json.obj("values" -> Json.fromValues(values.map(Json.fromString))))
      case Query.Nested(path, inner)      => nested(path, inner)
      case bool: Query.Bool => boolOf(bool)
      case Query.Native(source) => parse(source).getOrElse(Json.obj("match_none" -> Json.obj()))
    }

  /** The JSON of `sorts`. */
  def sorts(sorts: List[Sort]): Json =
    Json.fromValues(sorts.map(sort => Json.obj(sort.field -> Json.obj("order" -> Json.fromString(orderOf(sort.order))))))

  /** The cursor after a hit with the sort values `values`. */
  def cursorOf(values: Json): Cursor =
    Cursor(Base64.getUrlEncoder.withoutPadding.encodeToString(values.noSpaces.getBytes(StandardCharsets.UTF_8)))

  /** The sort values of `cursor`, or `None` when it was not written by [[dev.coilix.elasticsearch.QueryJson.cursorOf]]. */
  def valuesOf(cursor: Cursor): Option[Json] =
    scala.util.Try(String(Base64.getUrlDecoder.decode(cursor.value), StandardCharsets.UTF_8)).toOption
      .flatMap(parse(_).toOption)
      .filter(_.isArray)

  /** The JSON of a value of a field. */
  def valueOf(value: FieldValue): Json =
    value match {
      case FieldValue.Text(text)      => Json.fromString(text)
      case FieldValue.Whole(number)   => Json.fromLong(number)
      case FieldValue.Decimal(number) => Json.fromBigDecimal(number)
      case FieldValue.Flag(flag)      => Json.fromBoolean(flag)
      case FieldValue.Time(instant)   => Json.fromString(instant.toString)
    }

  private def single(kind: String, field: String, value: Json): Json =
    Json.obj(kind -> Json.obj(field -> value))

  private def nested(path: String, inner: Query): Json =
    Json.obj("nested" -> Json.obj("path" -> Json.fromString(path), "query" -> query(inner)))

  private def rangeOf(bounds: Query.Bounds): Json =
    Json.fromFields(
      List("gt" -> bounds.greaterThan, "gte" -> bounds.atLeast, "lt" -> bounds.lessThan, "lte" -> bounds.atMost).collect {
        case (name, Some(value)) => name -> valueOf(value)
      }
    )

  private def boolOf(bool: Query.Bool): Json =
    Json.obj(
      "bool" -> Json.fromFields(
        List("must" -> bool.must, "filter" -> bool.filter, "should" -> bool.should, "must_not" -> bool.mustNot).collect {
          case (name, queries) if queries.nonEmpty => name -> Json.fromValues(queries.map(query))
        } ++ bool.minimumShouldMatch.map(count => "minimum_should_match" -> Json.fromInt(count)).toList
      )
    )

  private def orderOf(order: SortOrder): String =
    order match {
      case SortOrder.Ascending  => "asc"
      case SortOrder.Descending => "desc"
    }
}
