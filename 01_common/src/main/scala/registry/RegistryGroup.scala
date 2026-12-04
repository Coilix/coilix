package dev.coilix.common
package registry

import cats.effect.IO
import cats.syntax.all.*

/**
 * A registry of registries, which initializes its registries in a phase, and the registries of the groups among them, so
 * initialization goes down through nested groups. Errors of all registries are collected into one
 * [[dev.coilix.common.registry.RegistryException]].
 *
 * @param keyBuilder
 *   how the group names its registries
 */
abstract class RegistryGroup(keyBuilder: KeyBuilder) extends Registry[Registry[?]](keyBuilder) {

  /** Initializes the group itself and then every registry of the phase in it and in the groups it holds. */
  def initPhase(phase: RegistryPhase, context: RegistryContext): IO[Unit] =
    init(context) >> all.traverse(registry => initOne(registry, phase, context).attempt).flatMap(RegistryGroup.combined)

  private def initOne(registry: Registry[?], phase: RegistryPhase, context: RegistryContext): IO[Unit] =
    registry match {
      case group: RegistryGroup => group.initPhase(phase, context)
      case single if single.phase == phase => single.init(context)
      case _                               => IO.unit
    }
}

/** Combining the results of registries. */
object RegistryGroup {

  private def combined(results: List[Either[Throwable, Unit]]): IO[Unit] = {
    val failures = results.collect { case Left(error) => error }
    val errors   = failures.collect { case error: RegistryException => error.errors }.flatten
    failures.find {
      case _: RegistryException => false
      case _ => true
    } match {
      case Some(other)             => IO.raiseError(other)
      case None if errors.nonEmpty => IO.raiseError(RegistryException(errors))
      case None                    => IO.unit
    }
  }
}
