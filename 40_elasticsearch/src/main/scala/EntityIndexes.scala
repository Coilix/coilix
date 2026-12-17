package dev.coilix.elasticsearch

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.annotation.Slf4s
import dev.coilix.common.CoilixException
import dev.coilix.entity.Entities
import dev.coilix.entity.EntityType
import dev.coilix.entity.RegisteredSequences
import dev.coilix.entity.Sequence

/**
 * The indexes of the registered entity types and of the sequences when the application starts: with `coilix.elasticsearch.install-on-start` it
 * installs them, as in development and tests, and otherwise it only checks them, so that the application stops with every
 * missing index and field listed instead of failing on its first request.
 *
 * @param types
 *   the entity types, all registered ones by default
 * @param sequences
 *   the sequences, all registered ones by default
 */
@Slf4s
case class EntityIndexes(
  installer: IndexInstaller,
  settings:  ElasticsearchSettings,
  types:     List[EntityType[?, ?]],
  sequences: List[Sequence]
) {

  /** Installs or checks every type and every cluster of a sequence, and fails with all their problems when there is any. */
  def prepare: IO[Unit] =
    (types.traverse(prepared), sequences.distinctBy(_.cluster).traverse(preparedFor)).mapN(_ ++ _).flatMap { results =>
      val problems = Entities.errorsOf(types).map(_.text.toString) ++ results.flatMap(_.left.toOption).map(_.text.toString)
      if (problems.isEmpty) logF.info(s"Indexes of ${types.size} entity types and ${sequences.size} sequences are ready")
      else IO.raiseError(CoilixException(problems.mkString("Entity indexes are not ready:\n", "\n", "")))
    }

  private def prepared(entityType: EntityType[?, ?]): IO[Either[ElasticsearchStartupError, Unit]] =
    if (settings.installOnStart) installer.install(entityType).value else installer.check(entityType).value

  private def preparedFor(sequence: Sequence): IO[Either[ElasticsearchStartupError, Unit]] = {
    val index = SequenceIndex(installer.clients)
    if (settings.installOnStart) index.install(sequence).value else index.check(sequence).value
  }
}

/** Indexes of the registered types and sequences. */
object EntityIndexes {

  /** The indexes of every registered entity type and sequence. */
  def registered(installer: IndexInstaller, settings: ElasticsearchSettings): EntityIndexes =
    EntityIndexes(installer, settings, Entities.all, RegisteredSequences.all)
}
