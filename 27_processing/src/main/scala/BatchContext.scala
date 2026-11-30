package dev.coilix.processing

/**
 * What a [[dev.coilix.processing.BatchProcessor]] knows about the batch it processes.
 *
 * @param shard
 *   the shard the batch belongs to
 * @param size
 *   the number of elements, 1 when a failed element is attempted again alone
 * @param attempt
 *   the attempt of the current step, counted from 1; it grows with `Retry` and `Pause` of a failed element
 */
case class BatchContext(shard: Shard, size: Int, attempt: Int)
