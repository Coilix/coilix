package dev.coilix.processing

import cats.effect.IO
import cats.syntax.all.*
import fs2.Chunk

/**
 * The work of a [[dev.coilix.processing.BatchProcessor]] on one shard: the elements of the source are grouped into batches,
 * each batch is processed, its failed elements are handled one by one by an [[dev.coilix.processing.ElementRecovery]], and
 * then the batch is acknowledged and its elements are forgotten by the delivery counts.
 */
private[processing] case class BatchRun[A](processor: BatchProcessor[A], shard: Shard, recovery: ElementRecovery) {

  /** Runs the work until the source ends, the shard stops or a decision ends it. */
  def run: IO[Unit] =
    ShardStream.run(
      shard,
      processor.source(shard),
      _.groupWithin(processor.batching.maxSize, processor.batching.maxWait).evalMap(handled)
    )

  private def handled(chunk: Chunk[A]): IO[Unit] =
    chunk.toList.traverse(delivered).flatMap { batch =>
      processed(batch).flatMap(_.traverse_((element, context, error) => retried(element, context, error))) *>
        acknowledged(batch) *> batch.traverse_((_, context) => shard.deliveries.settled(context.elementId))
    }

  private def delivered(element: A): IO[(A, ElementContext)] = {
    val elementId = processor.elementId(element)
    shard.deliveries.delivered(elementId).map(delivery => (element, ElementContext(shard, elementId, delivery, 1)))
  }

  private def processed(batch: List[(A, ElementContext)]): IO[List[(A, ElementContext, Throwable)]] =
    shard.metrics
      .timed(processor.process(batch.map(_._1), BatchContext(shard, batch.size, 1)), 0)
      .attempt
      .flatMap(result => failedOf(batch, result))

  private def failedOf(
    batch:  List[(A, ElementContext)],
    result: Either[Throwable, BatchResult[A]]
  ): IO[List[(A, ElementContext, Throwable)]] = {
    val errors = result.fold(error => batch.map((_, context) => context.elementId -> error).toMap, errorsOf)
    val failed = batch.flatMap((element, context) => errors.get(context.elementId).map((element, context, _)))
    shard.metrics.recordProcessed((batch.size - failed.size).toLong).as(failed)
  }

  private def errorsOf(result: BatchResult[A]): Map[String, Throwable] =
    result.failures.map((element, error) => processor.elementId(element) -> error).toMap

  private def retried(element: A, context: ElementContext, error: Throwable): IO[Unit] =
    recovery.failed(FailedStep(FailureStage.Process, element, alone(element)), context, error)

  private def alone(element: A)(context: ElementContext): IO[Unit] =
    processor
      .process(List(element), BatchContext(shard, 1, context.attempt))
      .flatMap(result => result.failures.headOption.fold(shard.metrics.recordProcessed(1))((_, error) => IO.raiseError(error)))

  private def acknowledged(batch: List[(A, ElementContext)]): IO[Unit] = {
    val elements = batch.map(_._1)
    val context  = ElementContext(shard, s"batch of ${batch.size}", batch.map(_._2.delivery).maxOption.getOrElse(1), 1)
    recovery.attempted(FailedStep(FailureStage.Acknowledge, elements, ackOf(elements)), context)
  }

  private def ackOf(elements: List[A])(context: ElementContext): IO[Unit] =
    processor.acknowledge(elements, BatchContext(shard, elements.size, context.attempt))
}

/** Creating the work of a batch processor. */
private[processing] object BatchRun {

  /** The work of `processor` on `shard`. */
  def apply[A](processor: BatchProcessor[A], shard: Shard, deadLetters: DeadLetterQueue, classifier: ErrorClassifier): BatchRun[A] =
    BatchRun(processor, shard, ElementRecovery.of(processor, shard, classifier, deadLetters))
}
