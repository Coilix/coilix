package com.example
package processing

import cats.effect.IO
import dev.coilix.diagnostics.HealthStatus
import dev.coilix.processing.DeadLetterBrowser
import dev.coilix.processing.ProcessorError
import dev.coilix.processing.ProcessorManager
import dev.coilix.processing.WorkerState
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

class ProcessingTest extends CatsEffectSuite with CoilixIOSuite {
  private given CoilixTestSetup = CoilixTestSetup.forApplication[ProcessingApplication.type]

  coilixTest("the shards of the export together export every customer") {
    within(bean[ProcessorManager].status(ShopProcessor.InvoiceExport).exists(_.all(WorkerState.Completed))).map { completed =>
      assert(completed)
      assertEquals(bean[Invoices].exportedCustomers, bean[Invoices].customers.toSet)
    }
  }

  coilixTest("the counters of the export count every invoice sent and no shard failed") {
    for {
      _      <- within(bean[ProcessorManager].status(ShopProcessor.InvoiceExport).exists(_.all(WorkerState.Completed)))
      status <- ProcessorError.raised(bean[ProcessorManager].status(ShopProcessor.InvoiceExport))
    } yield {
      assertEquals(status.shards.map(_.counters.processed).sum, bean[Invoices].customers.size.toLong)
      assertEquals(bean[ProcessorAlerts].failed, Nil)
    }
  }

  coilixTest("maintenance stops and starts the order watch through the manager") {
    val maintenance = bean[Maintenance]
    for {
      running <- within(maintenance.ordersRunning)
      paused  <- maintenance.pauseOrders
      _       <- ProcessorError.raised(maintenance.resumeOrders)
      resumed <- within(maintenance.ordersRunning)
    } yield {
      assert(running && resumed)
      assert(paused.isComplete)
      assert(bean[Orders].pollCount > 0)
    }
  }

  coilixTest("stopping the order loading saves the batch it has already read") {
    for {
      read   <- within(IO(bean[OrderFeed].readCount == 3))
      result <- ProcessorError.raised(bean[ProcessorManager].stop(ShopProcessor.OrderLoading))
    } yield {
      assert(read && result.isComplete)
      assertEquals(bean[OrderStore].saved, List(bean[OrderFeed].incoming))
    }
  }

  coilixTest("the booking retries a busy ledger and sends an invalid payment to dead letters") {
    for {
      booked  <- within(bean[ProcessorManager].status(ShopProcessor.PaymentBooking).exists(_.all(WorkerState.Completed)))
      letters <- bean[DeadLetterBrowser].list(ShopProcessor.PaymentBooking, 10)
      status  <- ProcessorError.raised(bean[ProcessorManager].status(ShopProcessor.PaymentBooking))
    } yield {
      assert(booked)
      assertEquals(bean[Payments].booked.sorted, List("payment-1", "payment-3"))
      assertEquals(
        letters.map(letter => (letter.elementId, letter.failure.message)),
        List(("payment-2:-40", "payment-2:-40 has a negative amount"))
      )
      assertEquals(status.shards.map(shard => (shard.counters.retried, shard.counters.deadLettered)), List((1L, 1L)))
    }
  }

  coilixTest("the indexing writes orders in one batch and skips the draft") {
    for {
      indexed <- within(bean[ProcessorManager].status(ShopProcessor.OrderIndexing).exists(_.all(WorkerState.Completed)))
      status  <- ProcessorError.raised(bean[ProcessorManager].status(ShopProcessor.OrderIndexing))
    } yield {
      assert(indexed)
      assertEquals(bean[SearchIndex].indexed, List("order-1", "order-3"))
      assertEquals(status.shards.map(shard => (shard.counters.processed, shard.counters.skipped)), List((2L, 1L)))
    }
  }

  coilixTest("the cart totals keep a total per cart and save it at the checkout") {
    within(bean[ProcessorManager].status(ShopProcessor.CartTotals).exists(_.all(WorkerState.Completed))).map { done =>
      assert(done)
      assertEquals(bean[Checkouts].saved, List("cart-1 paid 35"))
    }
  }

  coilixTest("maintenance holds the order loading, which degrades the health, and releases it") {
    val maintenance = bean[Maintenance]
    val loading     = bean[ProcessorManager].status(ShopProcessor.OrderLoading)
    for {
      _        <- within(loading.exists(_.all(WorkerState.Running)))
      held     <- maintenance.holdLoading
      _        <- maintenance.releaseLoading
      released <- within(loading.exists(_.all(WorkerState.Running)))
    } yield {
      assertEquals((held.status, held.reasons), (HealthStatus.Degraded, List("order-loading#0 is Paused")))
      assert(released)
    }
  }

  private def within(condition: IO[Boolean]): IO[Boolean] =
    condition.ifM(IO.pure(true), IO.sleep(10.millis) *> within(condition)).timeoutTo(5.seconds, IO.pure(false))
}
