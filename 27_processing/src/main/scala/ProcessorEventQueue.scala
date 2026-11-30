package dev.coilix.processing

import cats.effect.IO
import cats.effect.Resource
import cats.effect.std.Queue
import dev.coilix.annotation.Slf4s
import dev.coilix.common.ResourceIO
import dev.coilix.events.EventPublisher
import fs2.Stream
import scala.concurrent.duration.DurationInt

/**
 * Publishes the [[dev.coilix.processing.ProcessorEvent]]s of the manager in their order from a fiber of its own, so the
 * listeners never run on the control loop of the manager. Without an `EventPublisher` the events are dropped.
 */
private[processing] case class ProcessorEventQueue(queue: Option[Queue[IO, Option[ProcessorEvent]]]) {

  def enqueue(event: ProcessorEvent): IO[Unit] = queue.fold(IO.unit)(_.offer(Some(event)))
}

@Slf4s
private[processing] object ProcessorEventQueue {

  private val drainLimit = 5.seconds

  /** A queue whose fiber publishes the events left in it, for at most a few seconds, when the resource is released. */
  def resource(publisher: Option[EventPublisher]): ResourceIO[ProcessorEventQueue] =
    publisher.fold(Resource.pure[IO, ProcessorEventQueue](ProcessorEventQueue(None)))(draining)

  private def draining(publisher: EventPublisher): ResourceIO[ProcessorEventQueue] =
    for {
      queue <- Resource.eval(Queue.unbounded[IO, Option[ProcessorEvent]])
      _     <- Resource.make(Stream.fromQueueNoneTerminated(queue).evalMap(published(publisher)).compile.drain.start)(fiber =>
                 queue.offer(None) *> fiber.joinWithUnit.timeoutTo(drainLimit, fiber.cancel)
               )
    } yield ProcessorEventQueue(Some(queue))

  private def published(publisher: EventPublisher)(event: ProcessorEvent): IO[Unit] =
    delivered(publisher, event).handleErrorWith(error => logF.warn(s"A listener of $event failed", error))

  private def delivered(publisher: EventPublisher, event: ProcessorEvent): IO[Unit] =
    event match {
      case changed: ProcessorEvent.ShardStateChanged => publisher.tryPublish(changed).value.void
      case failed:  ProcessorEvent.ShardFailed       => publisher.tryPublish(failed).value.void
    }
}
