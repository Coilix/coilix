package dev.coilix.common
package registry

import scala.reflect.ClassTag

case class TestRegistryContext(properties: Map[String, String] = Map.empty, filters: List[RegistryFilter[?]] = Nil)
    extends RegistryContext {
  override def property(path: String): Option[String] = properties.get(path)

  override def profiles: Set[String] = Set.empty

  override def beans[T: ClassTag]: List[T] = filters.flatMap(summon[ClassTag[T]].unapply)

  override def classLoader: ClassLoader = getClass.getClassLoader
}
