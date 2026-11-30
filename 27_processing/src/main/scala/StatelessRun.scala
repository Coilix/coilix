package dev.coilix.processing

import cats.effect.IO
import fs2.Pipe

/**
 * The work of a [[dev.coilix.processing.StatelessProcessor]] on one shard: every element of the source is counted as delivered,
 * processed with the concurrency of the processor and acknowledged in the order of the source, and a failed step takes the
 * decision of an [[dev.coilix.processing.ElementRecovery]]. An element is forgotten by the delivery counts once it is
 * acknowledged.
 */
private[processing] case class StatelessRun[A](processor: StatelessProcessor[A], shard: Shard, recovery: ElementRecovery) {

  /** Runs the work until the source ends, the shard stops or a decision ends it. */
  def run: IO[Unit] =
    ShardStream.run(shard, processor.source(shard), _.evalMap(delivered).through(processing).evalMap(acknowledged))

  private def processing: Pipe[IO, (A, ElementContext), (A, ElementContext)] =
    processor.concurrency.through(elementOf)(processed)

  private def elementOf(delivered: (A, ElementContext)): A = delivered._1

  private def delivered(element: A): IO[(A, ElementContext)] = {
    val elementId = processor.elementId(element)
    shard.deliveries.delivered(elementId).map(delivery => (element, ElementContext(shard, elementId, delivery, 1)))
  }

  private def processed(element: A, context: ElementContext): IO[(A, ElementContext)] =
    recovery
      .attempted(
        FailedStep(FailureStage.Process, element, next => shard.metrics.timed(processor.process(element, next), 1)),
        context
      )
      .as((element, context))

  private def acknowledged(element: A, context: ElementContext): IO[Unit] =
    recovery.attempted(FailedStep(FailureStage.Acknowledge, element, processor.acknowledge(element, _)), context) *>
      shard.deliveries.settled(context.elementId)
}

/** Creating the work of a stateless processor. */
private[processing] object StatelessRun {

  /** The work of `processor` on `shard`. */
  def apply[A](
    processor:   StatelessProcessor[A],
    shard:       Shard,
    deadLetters: DeadLetterQueue,
    classifier:  ErrorClassifier
  ): StatelessRun[A] =
    StatelessRun(processor, shard, ElementRecovery.of(processor, shard, classifier, deadLetters))
}
