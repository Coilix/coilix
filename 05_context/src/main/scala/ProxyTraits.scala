package dev.coilix.context

import java.lang.reflect.Method

/**
 * The traits of a bean class for a proxy that a [[dev.coilix.context.DefinitionProcessor]] puts in front of a bean, such as
 * the one that runs `@Async` methods or caches `@Cacheable` ones.
 *
 * A JDK proxy implements traits only, so a method that the proxy handles has to be declared in one of them, and other beans
 * inject that trait.
 */
object ProxyTraits {

  /** Every trait that `beanClass` or one of its superclasses extends, with the traits those extend. */
  def of(beanClass: Class[?]): List[Class[?]] =
    List
      .unfold(Option[Class[?]](beanClass))(_.map(current => (current, Option(current.getSuperclass))))
      .flatMap(current => current.getInterfaces.toList.flatMap(withParents))
      .distinct

  /** The first of `traits` that declares `method`, by its name and parameter types. */
  def declaring(method: Method, traits: List[Class[?]]): Option[Class[?]] =
    traits.find(_.getMethods.exists(candidate => signature(candidate) == signature(method)))

  /** The name and parameter types of `method`, which identify it in every trait and class that has it. */
  def signature(method: Method): (String, List[Class[?]]) =
    (method.getName, method.getParameterTypes.toList)

  private def withParents(interface: Class[?]): List[Class[?]] =
    interface :: interface.getInterfaces.toList.flatMap(withParents)
}
