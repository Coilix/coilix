package dev.coilix.processing

import cats.effect.IO
import cats.effect.std.Supervisor
import dev.coilix.common.ResourceIO

/**
 * The engine of the `processing` module: each shard works on its own fiber of the cats-effect runtime of the application.
 *
 * It runs [[dev.coilix.processing.IOProcessor]] and [[dev.coilix.processing.StreamProcessor]]. The fibers belong to a `Supervisor`, so the ones still running are
 * cancelled when the engine closes with the context.
 */
case class FiberEngine(supervisor: Supervisor[IO]) extends ProcessorEngine {

  override def name: String = "fibers"

  override def supports(definition: ProcessorDefinition): Boolean =
    definition match {
      case _: IOProcessor        => true
      case _: StreamProcessor[?] => true
      case _ => false
    }

  override def start(definition: ProcessorDefinition, shard: Shard, events: WorkerEvents): IO[RunningWorker] =
    definition match {
      case processor: IOProcessor        => FiberWorker.start(supervisor, processor, processor.run(shard), shard, events)
      case processor: StreamProcessor[?] => FiberWorker.start(supervisor, processor, processor.run(shard), shard, events)
      case _ => IO.raiseError(IllegalArgumentException(s"$name does not run ${definition.getClass.getName}"))
    }
}

/** Creation of the [[dev.coilix.processing.FiberEngine]]. */
object FiberEngine {

  /** An engine whose fibers are cancelled when the resource is released. */
  def resource: ResourceIO[FiberEngine] =
    Supervisor[IO](await = false).map(FiberEngine(_))
}
