package dev.coilix.common
package registry

import scala.reflect.ClassTag

/**
 * What a [[dev.coilix.common.registry.Registry]] may look at when it is initialized: the configuration, the active profiles
 * and the beans of the context. The startup of an application gives it; in the phase
 * [[dev.coilix.common.registry.RegistryPhase.Bootstrap]] it has no beans yet.
 */
trait RegistryContext {

  /** The text of the configuration value at the path, such as `coilix.web.port`, when it is set. */
  def property(path: String): Option[String]

  /** The active profiles. */
  def profiles: Set[String]

  /** The beans of the type, none before the context is built. */
  def beans[T: ClassTag]: List[T]

  /** The class loader that finds the registered objects. */
  def classLoader: ClassLoader
}

/** Contexts for registries. */
object RegistryContext {

  /**
   * The context of a registry used outside an application, such as in a test without a context: no configuration, no
   * profiles, no beans and the class loader of the current thread.
   */
  def empty: RegistryContext =
    new RegistryContext {
      override def property(path: String): Option[String] = None

      override def profiles: Set[String] = Set.empty

      override def beans[T: ClassTag]: List[T] = Nil

      override def classLoader: ClassLoader = Thread.currentThread().getContextClassLoader
    }
}
