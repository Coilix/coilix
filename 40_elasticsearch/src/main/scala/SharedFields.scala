package dev.coilix.elasticsearch

import dev.coilix.entity.EntityType
import dev.coilix.entity.Query
import dev.coilix.entity.RepositoryError
import dev.coilix.entity.Search
import io.circe.Json

/**
 * Checks that a search of several entity types uses only fields that all of them map the same way. Elasticsearch searches
 * indexes that lack a field without an error and leaves their documents out, and sorts badly by a field of different types,
 * so the check fails such a search before it is sent.
 */
object SharedFields {

  /** The first field of `search` that some of `entityTypes` lack or map otherwise. */
  def unshared(entityTypes: List[EntityType[?, ?]], search: Search): Option[RepositoryError] = {
    val shapes = entityTypes.map(entityType => entityType.name -> Mappings.shapes(Mappings.fieldsOf(entityType.document.fields)))
    pathsOf(search).distinct.filterNot(_.startsWith("_")).flatMap(unsharedAt(shapes, _)).headOption
  }

  /** The paths of the fields that `search` compares and sorts by. */
  def pathsOf(search: Search): List[String] =
    pathsOf(search.query) ++ search.sort.map(_.field)

  /** The paths of the fields that `query` compares; a native query is not read. */
  def pathsOf(query: Query): List[String] =
    query match {
      case Query.Term(field, _)        => List(field)
      case Query.Terms(field, _)       => List(field)
      case Query.Range(field, _)       => List(field)
      case Query.Exists(field)         => List(field)
      case Query.Prefix(field, _)      => List(field)
      case Query.Wildcard(field, _)    => List(field)
      case Query.Match(field, _)       => List(field)
      case Query.MatchPhrase(field, _) => List(field)
      case Query.Nested(path, inner)   => path :: pathsOf(inner)
      case bool: Query.Bool => (bool.must ++ bool.filter ++ bool.should ++ bool.mustNot).flatMap(pathsOf)
      case Query.All | Query.Ids(_) | Query.Native(_) => Nil
    }

  /**
   * The fixed parameters of the mapping of `path` in `shapes`, also for a field inside the multi-fields of another, such as
   * the `keyword` of a text field.
   */
  def shapeAt(shapes: Map[String, FieldShape], path: String): Option[Map[String, Json]] =
    shapes.get(path).map(_.fixed).orElse {
      val split = path.lastIndexOf('.')
      Option.when(split > 0)((path.take(split), path.drop(split + 1))).flatMap { (parent, name) =>
        shapes.get(parent)
          .flatMap(_.parameters.get("fields"))
          .flatMap(_.hcursor.downField(name).focus)
          .flatMap(_.asObject)
          .map(FieldShape.of(_).fixed)
      }
    }

  private def unsharedAt(shapes: List[(String, Map[String, FieldShape])], path: String): Option[RepositoryError] = {
    val found   = shapes.map((name, fields) => name -> shapeAt(fields, path))
    val missing = found.collect { case (name, None) => name }
    if (missing.nonEmpty) Some(RepositoryError.FieldNotShared(path, missing))
    else Option.when(found.flatMap(_._2).distinct.sizeIs > 1)(RepositoryError.FieldNotShared(path, found.map(_._1)))
  }
}
