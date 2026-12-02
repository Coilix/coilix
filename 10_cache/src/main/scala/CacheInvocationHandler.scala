package dev.coilix.cache

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.context.ProxiedBean
import dev.coilix.context.ProxyTraits
import java.lang.reflect.InvocationHandler
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method

/**
 * Handles the calls of a cache proxy: a [[dev.coilix.annotation.Cacheable]] method loads its key once through its cache, a
 * [[dev.coilix.annotation.CacheEvict]] method removes from its cache after it succeeds, and other methods go to the bean.
 *
 * The bean is called only when the returned effect runs, so a call that is never run neither loads nor removes anything.
 *
 * @param target
 *   the bean behind the proxy
 * @param caches
 *   the caches of the methods
 * @param methods
 *   the cached methods by name and parameter types
 */
case class CacheInvocationHandler(target: AnyRef, caches: NamedCaches, methods: Map[(String, List[Class[?]]), CachedMethod])
    extends InvocationHandler {

  override def invoke(proxy: AnyRef, method: Method, arguments: Array[AnyRef]): AnyRef = {
    val values = Option(arguments).fold(List.empty[AnyRef])(_.toList)
    if (method.getDeclaringClass == classOf[ProxiedBean]) target
    else
      methods.get(ProxyTraits.signature(method)) match {
        case None                          => call(method, values)
        case Some(cached) if cached.either => EitherT(handled(cached, method, values, either = true).flatMap(eitherOf))
        case Some(cached)                  => handled(cached, method, values, either = false)
      }
  }

  private def handled(cached: CachedMethod, method: Method, values: List[AnyRef], either: Boolean): IO[Any] = {
    val run = IO.defer(if (either) valueOf(call(method, values)) else effectOf(call(method, values)))
    val key = cached.keyOf(values)
    caches.cache(cached.cache).flatMap { cache =>
      cached.action match {
        case CacheAction.Keep if either    =>
          cache
            .getOrLoad(key)(run.flatMap(unwrapped))
            .map(Right(_))
            .recover { case left: UncachedLeft => Left(left.error) }
        case CacheAction.Keep              => cache.getOrLoad(key)(run)
        case CacheAction.Evict(allEntries) =>
          run.flatTap(result => IO.whenA(succeeded(result, either))(if (allEntries) cache.invalidateAll else cache.invalidate(key)))
      }
    }
  }

  private def eitherOf(result: Any): IO[Either[Any, Any]] =
    result match {
      case either: Either[?, ?] => IO.pure(either)
      case other => IO.raiseError(IllegalStateException(s"An EitherT method gave $other instead of an Either"))
    }

  private def unwrapped(result: Any): IO[Any] =
    result match {
      case Right(value) => IO.pure(value)
      case Left(error)  => IO.raiseError(UncachedLeft(error))
      case other        => IO.pure(other)
    }

  private def succeeded(result: Any, either: Boolean): Boolean =
    !either ||
      (result match {
        case _: Left[?, ?] => false
        case _ => true
      })

  @SuppressWarnings(Array("org.wartremover.warts.AsInstanceOf"))
  private def effectOf(result: AnyRef): IO[Any] = result.asInstanceOf[IO[Any]]

  @SuppressWarnings(Array("org.wartremover.warts.AsInstanceOf"))
  private def valueOf(result: AnyRef): IO[Any] = result.asInstanceOf[EitherT[IO, Any, Any]].value

  private def call(method: Method, values: List[AnyRef]): AnyRef =
    try {
      method.invoke(target, values*)
    } catch {
      case failure: InvocationTargetException => throw Option(failure.getCause).getOrElse(failure)
    }
}
