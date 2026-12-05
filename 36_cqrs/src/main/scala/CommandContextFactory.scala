package dev.coilix.cqrs

import cats.effect.Resource
import dev.coilix.common.ResourceIO

/**
 * Builds the contexts of the application for one run of a command from its origin, such as a reader and a writer acting for
 * the principal; the resource is released after the effects.
 */
trait CommandContextFactory[Ctx, RCtx] {

  /** The contexts for the run with `origin`. */
  def contexts(origin: CommandOrigin): ResourceIO[CommandContexts[Ctx, RCtx]]
}

/** Ready-made factories. */
object CommandContextFactory {

  /** The factory that builds both contexts with `build`, without anything to release. */
  def pure[Ctx, RCtx](build: CommandOrigin => CommandContexts[Ctx, RCtx]): CommandContextFactory[Ctx, RCtx] =
    new CommandContextFactory[Ctx, RCtx] {
      override def contexts(origin: CommandOrigin): ResourceIO[CommandContexts[Ctx, RCtx]] = Resource.pure(build(origin))
    }
}
