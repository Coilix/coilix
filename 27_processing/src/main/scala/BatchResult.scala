package dev.coilix.processing

/**
 * What a [[dev.coilix.processing.BatchProcessor]] did with a batch: the elements that failed, each with its error, for example
 * the rejected documents of a bulk request. The other elements of the batch succeeded.
 *
 * @param failures
 *   the failed elements with their errors
 */
case class BatchResult[+A](failures: List[(A, Throwable)])

/** Building batch results. */
object BatchResult {

  /** Every element succeeded. */
  val succeeded: BatchResult[Nothing] = BatchResult(Nil)

  /** The given elements failed with their errors, the others succeeded. */
  def failed[A](failures: (A, Throwable)*): BatchResult[A] = BatchResult(failures.toList)
}
