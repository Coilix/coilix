package com.example
package processing

import cats.effect.IO
import dev.coilix.annotation.Repository
import fs2.Stream
import java.util.concurrent.atomic.AtomicReference

@Repository
final class Payments {
  private val ledger = AtomicReference(List.empty[String])

  private val attempts = AtomicReference(Map.empty[String, Int])

  val incoming: List[String] = List("payment-1", "payment-2:-40", "payment-3")

  def stream: Stream[IO, String] = Stream.emits(incoming)

  def book(payment: String): IO[Unit] =
    IO(attempts.updateAndGet(seen => seen.updated(payment, seen.getOrElse(payment, 0) + 1))).flatMap { seen =>
      if (payment.contains(":-")) IO.raiseError(InvalidPaymentException(payment))
      else if (seen(payment) == 1 && payment == "payment-1") IO.raiseError(LedgerBusyException())
      else IO(ledger.getAndUpdate(_ :+ payment)).void
    }

  def booked: List[String] = ledger.get
}
