package dev.coilix.processing

import cats.effect.IO
import dev.coilix.annotation.Slf4s
import java.util.concurrent.ThreadLocalRandom
import scala.concurrent.duration.FiniteDuration

/**
 * The work of a [[dev.coilix.processing.StatelessProcessor]] on one shard: every element of the source is processed and
 * acknowledged, and a failed step takes the decision of the processor's [[dev.coilix.processing.FailureHandling]].
 *
 * `Retry` and `Pause` wait in the worker, so the source takes nothing new meanwhile, and a stop of the shard ends the wait
 * without acknowledging the element. `Skip` and `DeadLetter` acknowledge the element. `Restart` and `Stop` end the work with
 * an [[dev.coilix.processing.ElementFailedException]]. An element is forgotten by the delivery counts once it is acknowledged.
 */
@Slf4s
private[processing] case class StatelessRun[A](
  processor:   StatelessProcessor[A],
  shard:       Shard,
  deadLetters: DeadLetterQueue,
  classifier:  ErrorClassifier
) {

  private val handling = shard.failures.getOrElse(processor.failures)

  private val describedLength = 200

  /** Runs the work until the source ends, the shard stops or a decision ends it. */
  def run: IO[Unit] = ShardStream.run(shard, processor.source(shard), _.evalMap(handled))

  private def handled(element: A): IO[Unit] = {
    val elementId = processor.elementId(element)
    shard.deliveries.delivered(elementId).flatMap { delivery =>
      val context = ElementContext(shard, elementId, delivery, 1)
      processed(element, context) *> acknowledged(element, context) *> shard.deliveries.settled(elementId)
    }
  }

  private def processed(element: A, context: ElementContext): IO[Unit] =
    attempted(FailedStep(FailureStage.Process, element, next => shard.metrics.timed(processor.process(element, next), 1)), context)

  private def acknowledged(element: A, context: ElementContext): IO[Unit] =
    attempted(FailedStep(FailureStage.Acknowledge, element, processor.acknowledge(element, _)), context)

  private def attempted(step: FailedStep[A], context: ElementContext): IO[Unit] =
    step
      .action(context)
      .handleErrorWith(error =>
        recovered(step, context, error, handling.decide(error, step.stage, context.delivery, classifier.classify(error)), 0)
      )

  private def recovered(
    step:     FailedStep[A],
    context:  ElementContext,
    error:    Throwable,
    decision: FailureDecision,
    retried:  Int
  ): IO[Unit] =
    decision match {
      case retry: FailureDecision.Retry if retried < retry.attempts => retrying(step, context, retry, retried)
      case FailureDecision.Retry(_, _, exhausted) => recovered(step, context, error, exhausted, 0)
      case FailureDecision.Pause(duration)        => pausing(step, context, error, duration)
      case FailureDecision.Skip                   => skipped(step, context, error)
      case FailureDecision.DeadLetter             => deadLettered(step, context, error)
      case FailureDecision.Restart                => IO.raiseError(ElementFailedException(step.stage, error, false))
      case FailureDecision.Stop                   => IO.raiseError(ElementFailedException(step.stage, error, true))
    }

  private def retrying(step: FailedStep[A], context: ElementContext, retry: FailureDecision.Retry, retried: Int): IO[Unit] =
    IO(ThreadLocalRandom.current.nextDouble()).flatMap { random =>
      waited(retry.backoff.delay(retried + 1, random)) *> shard.metrics.recordRetried *>
        again(step, context.nextAttempt)(recovered(step, _, _, retry, retried + 1))
    }

  private def pausing(step: FailedStep[A], context: ElementContext, error: Throwable, duration: FiniteDuration): IO[Unit] =
    logF.warn(s"Shard $shard pauses for $duration: ${failureOf(step, context, error)}") *> shard.metrics.recordPaused *>
      waited(duration) *> again(step, context.nextAttempt)(recovered(step, _, _, FailureDecision.Pause(duration), 0))

  private def again(step: FailedStep[A], context: ElementContext)(
    failed: (ElementContext, Throwable) => IO[Unit]
  ): IO[Unit] =
    step.action(context).handleErrorWith(failed(context, _))

  private def waited(delay: FiniteDuration): IO[Unit] =
    IO.race(IO.sleep(delay), shard.stopped).flatMap(_.fold(_ => IO.unit, _ => IO.raiseError(ElementInterruptedException(shard))))

  private def skipped(step: FailedStep[A], context: ElementContext, error: Throwable): IO[Unit] =
    logF.warn(s"Shard $shard skips ${failureOf(step, context, error)}") *> shard.metrics.recordSkipped

  private def deadLettered(step: FailedStep[A], context: ElementContext, error: Throwable): IO[Unit] =
    IO.realTimeInstant
      .map(FailureInfo.of(step.stage, error, _))
      .flatMap(failure => deadLetters.publish(entryOf(step, context, failure)))
      .handleErrorWith(publishing => IO.raiseError(ElementFailedException(step.stage, publishing, false))) *>
      shard.metrics.recordDeadLettered

  private def entryOf(step: FailedStep[A], context: ElementContext, failure: FailureInfo): DeadLetterEntry[A] =
    DeadLetterEntry(shard.processor, shard.index, context.elementId, step.element, failure, context.attempt, context.delivery)

  private def failureOf(step: FailedStep[A], context: ElementContext, error: Throwable): String =
    s"element ${described(context.elementId)} (delivery ${context.delivery}, attempt ${context.attempt}) after " +
      s"${error.getClass.getName}: ${error.getMessage} at stage ${step.stage}"

  private def described(elementId: String): String =
    if (elementId.length > describedLength) s"${elementId.take(describedLength)}..." else elementId
}
