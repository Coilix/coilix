package dev.coilix.boot

import dev.coilix.common.ClassTags.runtimeTypeOf
import dev.coilix.common.TypeInfo
import dev.coilix.common.registry.RegistryContext
import dev.coilix.config.Environment
import dev.coilix.context.ApplicationContext
import scala.reflect.ClassTag

/**
 * The [[dev.coilix.common.registry.RegistryContext]] of an application: the values and the active profiles of its
 * configuration, and the beans of its context once the context is built.
 *
 * @param environment
 *   the configuration of the application
 * @param context
 *   the context whose beans the registries see, `None` before it is built
 * @param classLoader
 *   the class loader that finds the registered objects
 */
case class EnvironmentRegistryContext(environment: Environment, context: Option[ApplicationContext], classLoader: ClassLoader)
    extends RegistryContext {

  override def property(path: String): Option[String] = environment.lookup[String](path).toOption.flatten

  override def profiles: Set[String] = environment.activeProfiles.toSet

  override def beans[T: ClassTag]: List[T] =
    context.fold(List.empty[T])(_.getBeansOfType[T](using TypeInfo.fromClass[T](runtimeTypeOf[T])))
}

/** Factories for [[dev.coilix.boot.EnvironmentRegistryContext]]. */
object EnvironmentRegistryContext {

  /** The context before the application context is built, without beans, with the class loader of the current thread. */
  def apply(environment: Environment): EnvironmentRegistryContext =
    EnvironmentRegistryContext(environment, None, Thread.currentThread().getContextClassLoader)

  /** The context with the beans of the application context, with the class loader of the current thread. */
  def apply(environment: Environment, context: ApplicationContext): EnvironmentRegistryContext =
    EnvironmentRegistryContext(environment, Some(context), Thread.currentThread().getContextClassLoader)
}
