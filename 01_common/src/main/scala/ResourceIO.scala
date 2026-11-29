package dev.coilix.common

import cats.effect.IO
import cats.effect.Resource

/**
 * A `Resource` of `IO`, the form in which Coilix acquires and releases everything that needs closing: beans made by a resource,
 * clients, consumers and services with a [[dev.coilix.common.ServiceLifecycle]]. It is the same type as `Resource[IO, A]`, so
 * both forms mix freely.
 */
type ResourceIO[A] = Resource[IO, A]

/** Resources of services with a [[dev.coilix.common.ServiceLifecycle]]. */
object ResourceIO {

  /** The service, started when the resource is acquired and stopped when it is released. */
  def lifecycle[S <: ServiceLifecycle](service: => S): ResourceIO[S] =
    lifecycleEval(IO(service))

  /** The service that `create` makes, started when the resource is acquired and stopped when it is released. */
  def lifecycleEval[S <: ServiceLifecycle](create: IO[S]): ResourceIO[S] =
    Resource.make(create.flatTap(_.start))(_.stop)
}
