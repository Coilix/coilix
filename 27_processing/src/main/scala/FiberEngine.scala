package dev.coilix.processing

import cats.effect.IO
import cats.effect.Resource
import cats.effect.std.Supervisor
import dev.coilix.common.ResourceIO

/**
 * The engine of the `processing` module: each shard works on its own fiber of the cats-effect runtime of the application.
 *
 * It runs [[dev.coilix.processing.IOProcessor]], [[dev.coilix.processing.StreamProcessor]],
 * [[dev.coilix.processing.StatelessProcessor]], [[dev.coilix.processing.BatchProcessor]] and
 * [[dev.coilix.processing.StatefulProcessor]], whose dead letters go to
 * `deadLetters`. The fibers belong to a `Supervisor`, so the ones still running are
 * cancelled when the engine closes with the context.
 */
case class FiberEngine(supervisor: Supervisor[IO], deadLetters: DeadLetterQueue, classifier: ErrorClassifier)
    extends ProcessorEngine {

  override def name: String = "fibers"

  override def supports(definition: ProcessorDefinition): Boolean =
    definition match {
      case _: IOProcessor                   => true
      case _: StreamProcessor[?]            => true
      case _: StatelessProcessor[?]         => true
      case _: BatchProcessor[?]             => true
      case _: StatefulProcessor[?, ?, ?, ?] => true
      case _ => false
    }

  override def start(definition: ProcessorDefinition, shard: Shard, events: WorkerEvents): IO[RunningWorker] =
    definition match {
      case processor: IOProcessor                   => FiberWorker.start(supervisor, processor, processor.run(shard), shard, events)
      case processor: StreamProcessor[?]            => FiberWorker.start(supervisor, processor, processor.run(shard), shard, events)
      case processor: StatelessProcessor[?]         =>
        FiberWorker.start(supervisor, processor, StatelessRun(processor, shard, deadLetters, classifier).run, shard, events)
      case processor: BatchProcessor[?]             =>
        FiberWorker.start(supervisor, processor, BatchRun(processor, shard, deadLetters, classifier).run, shard, events)
      case processor: StatefulProcessor[?, ?, ?, ?] =>
        FiberWorker.start(supervisor, processor, StatefulRun(processor, shard, deadLetters, classifier).run, shard, events)
      case _ => IO.raiseError(IllegalArgumentException(s"$name does not run ${definition.getClass.getName}"))
    }
}

/** Creation of the [[dev.coilix.processing.FiberEngine]]. */
object FiberEngine {

  /**
   * An engine whose fibers are cancelled when the resource is released, with dead letters sent to `deadLetters` and errors
   * classified by `classifier`.
   */
  def resource(deadLetters: DeadLetterQueue, classifier: ErrorClassifier = ErrorClassifier.default): ResourceIO[FiberEngine] =
    Supervisor[IO](await = false).map(FiberEngine(_, deadLetters, classifier))

  /** An engine with its own [[dev.coilix.processing.InMemoryDeadLetterQueue]] and the default error classifier. */
  def resource: ResourceIO[FiberEngine] =
    Resource.eval(InMemoryDeadLetterQueue.create()).flatMap(resource(_))
}
