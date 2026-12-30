package dev.coilix.cache

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.annotation.CacheEvict
import dev.coilix.annotation.Cacheable
import dev.coilix.common.GenericType
import dev.coilix.context.BeanDefinition
import dev.coilix.context.DefinitionProcessor
import dev.coilix.context.Dependency
import dev.coilix.context.ProxyTraits
import java.lang.reflect.Method

/**
 * Turns the definition of a bean with [[dev.coilix.annotation.Cacheable]] or [[dev.coilix.annotation.CacheEvict]] methods into
 * a definition of a proxy that keeps their results in the [[dev.coilix.cache.NamedCaches]] and removes them.
 *
 * The proxy implements every trait of the bean class and is registered under the trait that declares the cached methods, so
 * other beans inject that trait. The definition gets the named caches as an extra dependency. Definitions without such
 * methods stay as they are. The cache module provides this processor.
 */
final class CacheDefinitionProcessor extends DefinitionProcessor {

  /**
   * The proxy definition for a bean with cached methods.
   *
   * @throws dev.coilix.cache.InvalidCachedMethodException
   *   if a cached method does not return `IO` or `EitherT`, has both annotations, names no cache or an argument it does not
   *   have, no trait of the bean declares it, or the methods are declared in different traits
   */
  override def process(definition: BeanDefinition): BeanDefinition =
    cachedMethodsOf(definition.beanClass) match {
      case Nil     => definition
      case methods => proxied(definition, methods)
    }

  private def cachedMethodsOf(beanClass: Class[?]): List[Method] =
    if (beanClass.isInterface) Nil
    else
      beanClass.getMethods.toList
        .filter(method => method.isAnnotationPresent(classOf[Cacheable]) || method.isAnnotationPresent(classOf[CacheEvict]))
        .sortBy(_.getName)

  private def proxied(definition: BeanDefinition, methods: List[Method]): BeanDefinition = {
    val interfaces     = ProxyTraits.of(definition.beanClass)
    val service        = serviceTrait(definition, methods, interfaces)
    definition.copy(
      beanType     = definition.beanType.asSuper(service).getOrElse(GenericType.of(service)),
      factory      = CacheProxyFactory(
        definition.factory,
        interfaces,
        methods.map(method => ProxyTraits.signature(method) -> cached(definition, method)).toMap
      ),
      dependencies = definition.dependencies :+ Dependency.Required(GenericType.of(classOf[NamedCaches]))
    )
  }

  private def cached(definition: BeanDefinition, method: Method): CachedMethod = {
    val label               = s"Cached method ${method.getName} of bean '${definition.beanName}'"
    val (name, key, action) =
      (Option(method.getAnnotation(classOf[Cacheable])), Option(method.getAnnotation(classOf[CacheEvict]))) match {
        case (Some(keep), None)  => (keep.value, keep.key.toList, CacheAction.Keep)
        case (None, Some(evict)) => (evict.value, evict.key.toList, CacheAction.Evict(evict.allEntries))
        case _                   => throw InvalidCachedMethodException(s"$label has both @Cacheable and @CacheEvict; keep one")
      }
    if (name.isBlank) throw InvalidCachedMethodException(s"$label names no cache")
    key.find(position => position < 0 || position >= method.getParameterCount).foreach { position =>
      throw InvalidCachedMethodException(s"$label has no argument at position $position of its key")
    }
    CachedMethod(label, name, key, action, either(label, method))
  }

  private def either(label: String, method: Method): Boolean =
    if (classOf[IO[?]].isAssignableFrom(method.getReturnType)) false
    else if (classOf[EitherT[?, ?, ?]].isAssignableFrom(method.getReturnType)) true
    else throw InvalidCachedMethodException(s"$label must return IO or EitherT[IO, E, A], not ${method.getReturnType.getName}")

  private def serviceTrait(definition: BeanDefinition, methods: List[Method], interfaces: List[Class[?]]): Class[?] =
    methods.map(method => declaringTrait(definition, method, interfaces)).distinct match {
      case single :: Nil => single
      case several       =>
        throw InvalidCachedMethodException(
          List(
            s"The cached methods of bean '${definition.beanName}' are declared in several traits",
            s"(${several.map(_.getName).mkString(", ")}). Declare them in one trait, which other beans inject"
          ).mkString(" ")
        )
    }

  private def declaringTrait(definition: BeanDefinition, method: Method, interfaces: List[Class[?]]): Class[?] =
    ProxyTraits.declaring(method, interfaces).getOrElse {
      throw InvalidCachedMethodException(
        List(
          s"Cached method ${method.getName} of bean '${definition.beanName}' is not declared in a trait of the bean. Coilix",
          "caches it through a proxy of a trait, so declare the method in a trait that the bean extends and inject that trait"
        ).mkString(" ")
      )
    }
}
