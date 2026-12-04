package dev.coilix.boot

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.common.registry.Registries
import dev.coilix.common.registry.Registry
import dev.coilix.common.registry.RegistryContext
import dev.coilix.common.registry.RegistryException
import dev.coilix.common.registry.RegistryPhase
import dev.coilix.context.RegisteredBean

/** Initializes the registries of [[dev.coilix.common.registry.Registries]] during the startup and makes them beans. */
private[boot] object StartupRegistries {

  /** Initializes the registries of the phase, or gives a [[dev.coilix.boot.StartupError.InvalidRegistries]] with all errors. */
  def initialized(phase: RegistryPhase, context: RegistryContext): IO[Either[StartupError, Unit]] =
    Registries.initPhase(phase, context).attemptNarrow[RegistryException].map(_.leftMap(error =>
      StartupError.InvalidRegistries(error.errors)
    ))

  /** Each registry, and the registry of registries itself, as a bean named by its name, such as `coilixModules`. */
  def beans: List[RegisteredBean] = (Registries :: Registries.all).map(bean)

  private def bean(registry: Registry[?]): RegisteredBean =
    RegisteredBean.ofClass(registry.name, registry.getClass, registry)
}
