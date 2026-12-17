package dev.coilix.entity

import cats.effect.IO

/**
 * Who changes entities now, written as `createdBy` and `modifiedBy` of their documents. The application gives a bean that
 * reads it from its request context, such as the subject of the principal; without one, documents keep no author.
 */
trait EntityActor {

  /** The author of the changes made now, or `None` when there is none, such as in a background job without a user. */
  def current: IO[Option[String]]
}

/** Authors of changes. */
object EntityActor {

  /** No author. */
  val none: EntityActor = new EntityActor {
    override def current: IO[Option[String]] = IO.pure(None)
  }

  /** Always `name`, such as the name of a background job. */
  def fixed(name: String): EntityActor = new EntityActor {
    override def current: IO[Option[String]] = IO.pure(Some(name))
  }
}
