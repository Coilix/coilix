package com.example
package processing

import cats.effect.IO
import dev.coilix.annotation.Component
import dev.coilix.annotation.EventListener
import dev.coilix.processing.ProcessorEvent
import dev.coilix.processing.WorkerState
import java.util.concurrent.atomic.AtomicReference

@Component
class ProcessorAlerts {
  private val failedShards = AtomicReference(List.empty[String])

  def failed: List[String] = failedShards.get

  @EventListener
  def stateChanged(event: ProcessorEvent.ShardStateChanged): IO[Unit] =
    IO.whenA(event.to == WorkerState.Failed)(IO(failedShards.getAndUpdate(_ :+ s"${event.processor.name}#${event.shard}")).void)
}
