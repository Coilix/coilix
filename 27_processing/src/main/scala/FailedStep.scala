package dev.coilix.processing

import cats.effect.IO

/**
 * A step of an element of a [[dev.coilix.processing.StatelessProcessor]] that failed and may be attempted again.
 *
 * @param stage
 *   the stage of the step
 * @param element
 *   the element
 * @param action
 *   the step, run with the context of each attempt
 */
private[processing] case class FailedStep[A](stage: FailureStage, element: A, action: ElementContext => IO[Unit])
