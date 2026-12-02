package com.example
package processing

import cats.effect.IO
import dev.coilix.annotation.Component
import dev.coilix.common.EitherIO
import dev.coilix.processing.ProcessingHealth
import dev.coilix.processing.ProcessorError
import dev.coilix.processing.ProcessorManager
import dev.coilix.processing.StopResult
import dev.coilix.processing.WorkerState

@Component
final class Maintenance(processors: ProcessorManager) {
  def pauseOrders: IO[StopResult] = ProcessorError.raised(processors.stop(ShopProcessor.OrderWatch))

  def resumeOrders: EitherIO[ProcessorError, Unit] = processors.start(ShopProcessor.OrderWatch)

  def holdLoading: IO[ProcessingHealth] =
    ProcessorError.raised(processors.pause(ShopProcessor.OrderLoading)) *> processors.health

  def releaseLoading: IO[Unit] = ProcessorError.raised(processors.resume(ShopProcessor.OrderLoading))

  def ordersRunning: IO[Boolean] =
    processors.status(ShopProcessor.OrderWatch).fold(_ => false, _.all(WorkerState.Running))
}
