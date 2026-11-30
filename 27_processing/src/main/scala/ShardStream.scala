package dev.coilix.processing

import cats.effect.IO
import cats.effect.std.Queue
import fs2.Chunk
import fs2.Pipe
import fs2.Stream

/**
 * The work of a processor built from a source and a flow: the source, ended by the stop signal of the shard, through the flow.
 *
 * The source runs apart from the flow and hands its chunks over a synchronous queue that ends with `None`, so the stop signal
 * interrupts only the reading, never a step of the flow, and the flow always sees the end of its elements. A paused shard holds
 * the reading, while the elements already handed over go on. Every element handed to the flow counts as received.
 */
private[processing] object ShardStream {

  /** Runs `source` through `flow` until the source ends, the shard stops or the flow fails. */
  def run[A](shard: Shard, source: Stream[IO, A], flow: Pipe[IO, A, Any]): IO[Unit] =
    Stream
      .eval(Queue.synchronous[IO, Option[Chunk[A]]])
      .flatMap(queue => Stream.fromQueueNoneTerminatedChunk(queue).through(flow).concurrently(reading(shard, source, queue)))
      .compile
      .drain

  private def reading[A](shard: Shard, source: Stream[IO, A], queue: Queue[IO, Option[Chunk[A]]]): Stream[IO, Unit] =
    source.chunks
      .pauseWhen(shard.pauseSignal)
      .evalMap(chunk => queue.offer(Some(chunk)) *> shard.metrics.recordReceived(chunk.size.toLong))
      .interruptWhen(shard.stopped.attempt) ++
      Stream.eval(queue.offer(None))
}
