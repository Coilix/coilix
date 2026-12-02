package dev.coilix.cache

import dev.coilix.context.BeanCreationException
import dev.coilix.context.InstanceFactory
import dev.coilix.context.ProxiedBean
import java.lang.reflect.Proxy

/**
 * Creates a bean with the original factory and returns it wrapped in a proxy that handles its cached methods through a
 * [[dev.coilix.cache.CacheInvocationHandler]].
 *
 * The [[dev.coilix.cache.NamedCaches]] are the last argument, after the arguments of the original factory.
 *
 * @param original
 *   creates the bean behind the proxy
 * @param interfaces
 *   the traits the proxy implements
 * @param methods
 *   the cached methods by name and parameter types
 */
case class CacheProxyFactory(
  original:   InstanceFactory,
  interfaces: List[Class[?]],
  methods:    Map[(String, List[Class[?]]), CachedMethod]
) extends InstanceFactory {

  override def create(arguments: List[AnyRef]): AnyRef =
    arguments.lastOption match {
      case Some(caches: NamedCaches) =>
        val target = original.create(arguments.dropRight(1))
        Proxy.newProxyInstance(
          target.getClass.getClassLoader,
          (interfaces :+ classOf[ProxiedBean]).toArray,
          CacheInvocationHandler(target, caches, methods)
        )
      case _                         => throw BeanCreationException("A bean with cached methods was created without the NamedCaches argument")
    }
}
