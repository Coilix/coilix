package dev.coilix.processing

import cats.effect.IO
import dev.coilix.annotation.Slf4s
import java.util.concurrent.ThreadLocalRandom
import scala.concurrent.duration.FiniteDuration

/**
 * Runs a step of an element of an [[dev.coilix.processing.ElementProcessor]] and, when it fails, takes the decision of the
 * [[dev.coilix.processing.FailureHandling]].
 *
 * `Retry` and `Pause` wait and run the step again, and a stop of the shard ends the wait with an
 * [[dev.coilix.processing.ElementInterruptedException]], without acknowledging the element. `Skip` and `DeadLetter` complete
 * the step, so the element is acknowledged. `Restart` and `Stop` end the work with an
 * [[dev.coilix.processing.ElementFailedException]], and so does a failed publication of a dead letter.
 *
 * @param shard
 *   the shard of the elements
 * @param handling
 *   the failure handling of the processor after its configuration
 * @param classifier
 *   the classifier of errors
 * @param deadLetters
 *   where dead letters go
 */
@Slf4s
private[processing] case class ElementRecovery(
  shard:       Shard,
  handling:    FailureHandling,
  classifier:  ErrorClassifier,
  deadLetters: DeadLetterQueue
) {

  private val describedLength = 200

  /** Runs the step and handles its failure. */
  def attempted[A](step: FailedStep[A], context: ElementContext): IO[Unit] =
    step.action(context).handleErrorWith(failed(step, context, _))

  /** Handles the failure of the step with `error`. */
  def failed[A](step: FailedStep[A], context: ElementContext, error: Throwable): IO[Unit] =
    recovered(step, context, error, handling.decide(error, step.stage, context.delivery, classifier.classify(error)), 0)

  private def recovered[A](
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

  private def retrying[A](step: FailedStep[A], context: ElementContext, retry: FailureDecision.Retry, retried: Int): IO[Unit] =
    IO(ThreadLocalRandom.current.nextDouble()).flatMap { random =>
      waited(retry.backoff.delay(retried + 1, random)) *> shard.metrics.recordRetried *>
        again(step, context.nextAttempt)(recovered(step, _, _, retry, retried + 1))
    }

  private def pausing[A](step: FailedStep[A], context: ElementContext, error: Throwable, duration: FiniteDuration): IO[Unit] =
    logF.warn(s"Shard $shard pauses for $duration: ${failureOf(step, context, error)}") *> shard.metrics.recordPaused *>
      waited(duration) *> again(step, context.nextAttempt)(recovered(step, _, _, FailureDecision.Pause(duration), 0))

  private def again[A](step: FailedStep[A], context: ElementContext)(
    failed: (ElementContext, Throwable) => IO[Unit]
  ): IO[Unit] =
    step.action(context).handleErrorWith(failed(context, _))

  private def waited(delay: FiniteDuration): IO[Unit] =
    IO.race(IO.sleep(delay), shard.stopped).flatMap(_.fold(_ => IO.unit, _ => IO.raiseError(ElementInterruptedException(shard))))

  private def skipped[A](step: FailedStep[A], context: ElementContext, error: Throwable): IO[Unit] =
    logF.warn(s"Shard $shard skips ${failureOf(step, context, error)}") *> shard.metrics.recordSkipped

  private def deadLettered[A](step: FailedStep[A], context: ElementContext, error: Throwable): IO[Unit] =
    IO.realTimeInstant
      .map(FailureInfo.of(step.stage, error, _))
      .flatMap(failure => deadLetters.publish(entryOf(step, context, failure)))
      .handleErrorWith(publishing => IO.raiseError(ElementFailedException(step.stage, publishing, false))) *>
      shard.metrics.recordDeadLettered

  private def entryOf[A](step: FailedStep[A], context: ElementContext, failure: FailureInfo): DeadLetterEntry[A] =
    DeadLetterEntry(shard.processor, shard.index, context.elementId, step.element, failure, context.attempt, context.delivery)

  private def failureOf[A](step: FailedStep[A], context: ElementContext, error: Throwable): String =
    List(
      s"element ${described(context.elementId)} (delivery ${context.delivery}, attempt ${context.attempt}) after",
      s"${error.getClass.getName}: ${error.getMessage} at stage ${step.stage}"
    ).mkString(" ")

  private def described(elementId: String): String =
    if (elementId.length > describedLength) s"${elementId.take(describedLength)}..." else elementId
}

/** Creating the recovery of a shard. */
private[processing] object ElementRecovery {

  /** The recovery of the elements of `processor` on `shard`, with the failure handling of the shard when it has one. */
  def of(processor: ElementProcessor[?], shard: Shard, classifier: ErrorClassifier, deadLetters: DeadLetterQueue): ElementRecovery =
    ElementRecovery(shard, shard.failures.getOrElse(processor.failures), classifier, deadLetters)
}
