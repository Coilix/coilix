package dev.coilix.elasticsearch

import cats.syntax.all.*
import dev.coilix.entity.Access
import dev.coilix.entity.AccessNode
import dev.coilix.entity.DocumentInfo
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityType
import dev.coilix.entity.Revision
import dev.coilix.entity.Stored
import io.circe.ACursor
import io.circe.Json
import io.circe.parser.parse
import java.time.Instant

/**
 * Writes entities with their fields of the framework as `_source` and reads them back from hits, with the revision and the
 * index of the hit.
 */
object DocumentCodec {

  /** The name of the object of the fields of the framework in `_source`. */
  val DocumentField: String = "document"

  /** The `_source` of `entity` with the identifier `id` and the fields of the framework of `document`. */
  def sourceOf[E <: Entity](entityType: EntityType[E, ?], id: String, entity: E, document: DocumentInfo): Either[String, Json] =
    parse(entityType.document.write(entity)).leftMap(_.getMessage).flatMap { json =>
      json.asObject.toRight(s"${entityType.name} is not written as a JSON object").map { fields =>
        Json.fromJsonObject(fields.add(DocumentField, documentJson(id, document)))
      }
    }

  /** The stored entity of a hit or of a response of a get, with `_source`, `_seq_no`, `_primary_term`, `_version` and `_index`. */
  def storedOf[E <: Entity](entityType: EntityType[E, ?], hit: Json): Either[String, Stored[E]] = {
    val cursor = hit.hcursor
    val source = cursor.downField("_source").focus.flatMap(_.asObject).toRight(s"A hit of ${entityType.name} has no _source")
    source.flatMap { fields =>
      val document = fields(DocumentField).getOrElse(Json.obj()).hcursor
      entityType.document.read(Json.fromJsonObject(fields.remove(DocumentField)).noSpaces).map { entity =>
        Stored(entity, infoOf(document, revisionOf(cursor), cursor.downField("_index").as[String].toOption))
      }
    }
  }

  /** The revision of a hit, when it has one. */
  def revisionOf(cursor: ACursor): Option[Revision] =
    (cursor.downField("_seq_no").as[Long].toOption, cursor.downField("_primary_term").as[Long].toOption).mapN { (number, term) =>
      Revision(number, term, cursor.downField("_version").as[Long].getOrElse(0L))
    }

  private def documentJson(id: String, document: DocumentInfo): Json =
    Json.fromFields(
      List("id" -> Json.fromString(id))                                                        ++
        document.createdAt.map(time => "createdAt" -> Json.fromString(time.toString)).toList   ++
        document.createdBy.map(who => "createdBy" -> Json.fromString(who)).toList              ++
        document.modifiedAt.map(time => "modifiedAt" -> Json.fromString(time.toString)).toList ++
        document.modifiedBy.map(who => "modifiedBy" -> Json.fromString(who)).toList            ++
        document.access.map(access => "access" -> accessJson(access)).toList
    )

  private def accessJson(access: Access): Json =
    Json.fromFields(
      access.owner.map(owner => "owner" -> Json.fromString(owner.value)).toList ++ List(
        "path"             -> nodes(access.path),
        "participants"     -> nodes(access.participants.toList.sortBy(_.value)),
        "participantPaths" -> nodes(access.participantPaths.toList.sortBy(_.value))
      )
    )

  private def nodes(values: List[AccessNode]): Json = Json.fromValues(values.map(node => Json.fromString(node.value)))

  private def infoOf(document: ACursor, revision: Option[Revision], index: Option[String]): DocumentInfo =
    DocumentInfo(
      instantOf(document.downField("createdAt")),
      document.downField("createdBy").as[String].toOption,
      instantOf(document.downField("modifiedAt")),
      document.downField("modifiedBy").as[String].toOption,
      accessOf(document.downField("access")),
      revision,
      index
    )

  private def instantOf(cursor: ACursor): Option[Instant] =
    cursor.as[String].toOption.flatMap(text => scala.util.Try(Instant.parse(text)).toOption)

  private def accessOf(cursor: ACursor): Option[Access] =
    cursor.focus.flatMap(_.asObject).map { _ =>
      Access(
        cursor.downField("owner").as[String].toOption.map(AccessNode(_)),
        nodesOf(cursor.downField("path")),
        nodesOf(cursor.downField("participants")).toSet,
        nodesOf(cursor.downField("participantPaths")).toSet
      )
    }

  private def nodesOf(cursor: ACursor): List[AccessNode] =
    cursor.as[List[String]].getOrElse(Nil).map(AccessNode(_))
}
