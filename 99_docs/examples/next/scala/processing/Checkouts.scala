package com.example
package processing

import cats.effect.IO
import dev.coilix.annotation.Repository
import java.util.concurrent.atomic.AtomicReference

@Repository
final class Checkouts {
  private val totals = AtomicReference(List.empty[String])

  def saveAll(closed: List[String]): IO[Unit] = IO(totals.getAndUpdate(_ ++ closed)).void

  def saved: List[String] = totals.get
}
