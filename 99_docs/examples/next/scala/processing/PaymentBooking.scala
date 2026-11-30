package com.example
package processing

import cats.effect.IO
import dev.coilix.processing.Backoff
import dev.coilix.processing.Concurrency
import dev.coilix.processing.ElementContext
import dev.coilix.processing.FailureDecision.*
import dev.coilix.processing.FailureHandling
import dev.coilix.processing.Shard
import dev.coilix.processing.StatelessProcessor
import dev.coilix.processing.annotation.Processor
import fs2.Stream
import scala.concurrent.duration.DurationInt

@Processor
final class PaymentBooking(payments: Payments) extends StatelessProcessor[String] {
  override val id: ShopProcessor = ShopProcessor.PaymentBooking

  override def source(shard: Shard): Stream[IO, String] = payments.stream

  override def process(payment: String, context: ElementContext): IO[Unit] = payments.book(payment)

  override def concurrency: Concurrency[String] = Concurrency.parallel(4)

  override def failures: FailureHandling =
    FailureHandling
      .on[LedgerBusyException](retry(Backoff.exponential(10.millis, 1.second)).upTo(3).thenPause(1.minute))
      .on[InvalidPaymentException](DeadLetter)
      .poisonAfter(3)(Stop)
}
