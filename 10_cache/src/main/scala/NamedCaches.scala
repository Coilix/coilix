package dev.coilix.cache

import cats.effect.IO
import cats.effect.Resource
import cats.effect.std.AtomicCell
import cats.syntax.all.*
import dev.coilix.common.ResourceIO

/**
 * The caches of [[dev.coilix.annotation.Cacheable]] and [[dev.coilix.annotation.CacheEvict]] methods, opened by name on their
 * first use with the settings of `coilix.caches.<name>` and closed with the context.
 *
 * The application reaches the same caches through this bean, for example to read their statistics or to empty one.
 *
 * @param caches
 *   opens the caches
 * @param opened
 *   the caches opened so far, each with what closes it
 */
case class NamedCaches(caches: Caches, opened: AtomicCell[IO, Map[String, (Cache[Any, Any], IO[Unit])]]) {

  /** The cache of the name, opened now if no method used it before. */
  def cache(name: String): IO[Cache[Any, Any]] =
    opened.evalModify(open =>
      open.get(name) match {
        case Some((cache, _)) => IO.pure((open, cache))
        case None             => caches.resource[Any, Any](name).allocated.map(created => (open.updated(name, created), created._1))
      }
    )

  /** The names of the caches opened so far. */
  def names: IO[Set[String]] = opened.get.map(_.keySet)

  private def close: IO[Unit] = opened.get.flatMap(_.values.toList.traverse_(_._2))
}

/** Creating [[dev.coilix.cache.NamedCaches]]. */
object NamedCaches {

  /** The named caches of `caches`, each closed when the resource is released. */
  def resource(caches: Caches): ResourceIO[NamedCaches] =
    Resource.make(AtomicCell[IO].of(Map.empty[String, (Cache[Any, Any], IO[Unit])]).map(NamedCaches(caches, _)))(_.close)
}
