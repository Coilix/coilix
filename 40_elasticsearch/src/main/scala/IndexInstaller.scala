package dev.coilix.elasticsearch

import cats.data.EitherT
import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.common.EitherIO
import dev.coilix.entity.EntityType
import io.circe.Json

/**
 * Creates and checks the indexes of entity types. Installing only adds: it puts the index template of the alias, creates the
 * first index of a type without partitions and, when the existing indexes lack fields or have other updatable settings of
 * fields, such as `ignore_above`, puts the mapping on them. A field whose type or another setting that an existing index
 * keeps, such as `index`, `analyzer` or `format`, changed is an error, because only a reindex changes it. Checking changes
 * nothing and reports what installing would do.
 */
case class IndexInstaller(clients: ElasticsearchClients) {

  /** Creates the indexes of `entityType` and adds its missing fields. */
  def install(entityType: EntityType[?, ?]): EitherIO[ElasticsearchStartupError, Unit] =
    clientOf(entityType).flatMap { client =>
      val index = EntityIndex.of(entityType, client)
      EitherT.liftF(putTemplate(client, index) *> createFirst(client, index)).flatMap(_ => addFields(client, index))
    }

  /** Checks that the indexes of `entityType` exist and hold all its fields with their types. */
  def check(entityType: EntityType[?, ?]): EitherIO[ElasticsearchStartupError, Unit] =
    clientOf(entityType).flatMap { client =>
      val index = EntityIndex.of(entityType, client)
      EitherT(mappingsOf(client, index)).flatMap(checked(index, _))
    }

  /** The client of the cluster of `entityType`, or the error that it is not configured. */
  def clientOf(entityType: EntityType[?, ?]): EitherIO[ElasticsearchStartupError, ElasticsearchClient] =
    EitherT.fromOption[IO](
      clients.find(entityType.cluster),
      ElasticsearchStartupError.UnknownCluster(s"Entity type ${entityType.name}", entityType.cluster, clients.names)
    )

  private def putTemplate(client: ElasticsearchClient, index: EntityIndex): IO[Unit] = {
    val request = RestRequest.json("PUT", s"/_index_template/${index.template}", templateOf(index))
    client.write(labels(index, "put-template"))(request).flatMap(client.successful(request)).void
  }

  private def templateOf(index: EntityIndex): Json =
    Json.obj(
      "index_patterns" -> Json.arr(Json.fromString(index.pattern)),
      "priority"       -> Json.fromInt(100),
      "template"       -> Json.obj(
        "mappings" -> Mappings.mapping(Mappings.fieldsOf(index.entityType.document.fields)),
        "aliases"  -> Json.obj(index.alias -> Json.obj())
      )
    )

  private def createFirst(client: ElasticsearchClient, index: EntityIndex): IO[Unit] =
    IO.unlessA(index.partitioned) {
      exists(client, index).flatMap(present => IO.unlessA(present)(createIndex(client, index)))
    }

  private def createIndex(client: ElasticsearchClient, index: EntityIndex): IO[Unit] = {
    val request = RestRequest.json("PUT", s"/${index.firstIndex}", Json.obj())
    client.write(labels(index, "create-index"))(request).flatMap { response =>
      if (response.status == 400 && response.errorReason.startsWith("resource_already_exists_exception")) IO.unit
      else client.successful(request)(response).void
    }
  }

  private def exists(client: ElasticsearchClient, index: EntityIndex): IO[Boolean] =
    client.read(labels(index, "exists"))(RestRequest("HEAD", s"/_alias/${index.alias}")).map(_.successful)

  private def addFields(client: ElasticsearchClient, index: EntityIndex): EitherIO[ElasticsearchStartupError, Unit] =
    EitherT(mappingsOf(client, index)).flatMap { mappings =>
      withoutConflicts(index, mappings).semiflatMap(difference => IO.unlessA(difference.current)(putMapping(client, index)))
    }

  private def putMapping(client: ElasticsearchClient, index: EntityIndex): IO[Unit] = {
    val body    = Json.obj("properties" -> Mappings.properties(Mappings.fieldsOf(index.entityType.document.fields)))
    val request = RestRequest.json("PUT", s"/${index.alias}/_mapping", body)
    client.write(labels(index, "put-mapping"))(request).flatMap(client.successful(request)).void
  }

  private def mappingsOf(
    client: ElasticsearchClient,
    index:  EntityIndex
  ): IO[Either[ElasticsearchStartupError, List[Map[String, FieldShape]]]] = {
    val request = RestRequest("GET", s"/${index.alias}/_mapping")
    client.read(labels(index, "get-mapping"))(request).flatMap { response =>
      if (response.status == 404) IO.pure(Right(Nil))
      else client.successful(request)(response).map(ok => Right(shapesOf(ok.body)))
    }
  }

  private def shapesOf(body: Json): List[Map[String, FieldShape]] =
    body.asObject.toList.flatMap(_.values).map { mapping =>
      mapping.hcursor.downField("mappings").downField("properties").focus.flatMap(_.asObject).fold(Map.empty)(FieldShape.allOf(_))
    }

  private def withoutConflicts(
    index:    EntityIndex,
    mappings: List[Map[String, FieldShape]]
  ): EitherIO[ElasticsearchStartupError, MappingDifference] = {
    val difference = MappingDifference.of(Mappings.shapes(Mappings.fieldsOf(index.entityType.document.fields)), mappings)
    EitherT.cond[IO](
      difference.conflicts.isEmpty,
      difference,
      ElasticsearchStartupError.ConflictingFields(index.entityType.name, index.alias, difference.conflicts)
    )
  }

  private def checked(index: EntityIndex, mappings: List[Map[String, FieldShape]]): EitherIO[ElasticsearchStartupError, Unit] =
    withoutConflicts(index, mappings).subflatMap { difference =>
      val name = index.entityType.name
      if (mappings.isEmpty && !index.partitioned) Left(ElasticsearchStartupError.MissingIndex(name, index.alias))
      else if (difference.missing.nonEmpty) Left(ElasticsearchStartupError.MissingFields(name, index.alias, difference.missing))
      else if (difference.changed.nonEmpty) Left(ElasticsearchStartupError.OutdatedFields(name, index.alias, difference.changed))
      else Right(())
    }

  private def labels(index: EntityIndex, operation: String): RequestLabels =
    RequestLabels(index.entityType.name, operation)
}
