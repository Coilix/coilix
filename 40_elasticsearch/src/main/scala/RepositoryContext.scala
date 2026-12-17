package dev.coilix.elasticsearch

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.annotation.Slf4s
import dev.coilix.entity.AccessHierarchy
import dev.coilix.entity.Change
import dev.coilix.entity.Entity
import dev.coilix.entity.EntityActor
import dev.coilix.entity.EntityChangeListener

/**
 * What every repository of a cluster shares: the client, the hierarchy of access, the author of changes and the listeners
 * of changes, and the caches of documents.
 */
@Slf4s
case class RepositoryContext(
  client:    ElasticsearchClient,
  hierarchy: AccessHierarchy,
  actor:     EntityActor,
  listeners: List[EntityChangeListener],
  caches:    EntityCaches = EntityCaches.none
) {

  /** Tells every listener about `change`; a failing listener is logged and counted, and does not undo the change. */
  def published[E <: Entity](change: Change[E]): IO[Change[E]] =
    listeners.traverse_(listener => notified(listener, change)).as(change)

  private def notified[E <: Entity](listener: EntityChangeListener, change: Change[E]): IO[Unit] =
    listener.onChange(change).handleErrorWith { error =>
      val name = listener.name
      logF.error(s"Listener $name failed on a change of ${change.entityType.name}", error) *>
        client.metrics.listenerFailed(change.entityType.name, name)
    }
}
