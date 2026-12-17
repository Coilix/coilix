package com.example
package processing

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.processing.IOProcessor
import dev.coilix.processing.Shard
import dev.coilix.processing.ShardKeys
import dev.coilix.processing.annotation.Processor

@Processor
final class InvoiceExport(invoices: Invoices) extends IOProcessor {
  override val id: ShopProcessor = ShopProcessor.InvoiceExport

  override def defaultShards: Int = 2

  override def run(shard: Shard): IO[Unit] =
    invoices.shops
      .filter(shop => shard.owns(ShardKeys.slotOf(shop, shard.slots.slotCount)))
      .traverse_(shop => shard.metrics.timed(IO.blocking(invoices.send(shop)), count = 1))
}
