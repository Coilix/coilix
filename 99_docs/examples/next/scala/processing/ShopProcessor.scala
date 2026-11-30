package com.example
package processing

import dev.coilix.processing.ProcessorId

sealed trait ShopProcessor extends ProcessorId

object ShopProcessor {
  case object InvoiceExport extends ShopProcessor

  case object OrderWatch extends ShopProcessor

  case object OrderLoading extends ShopProcessor

  case object OrderArchiving extends ShopProcessor

  case object PaymentBooking extends ShopProcessor

  case object OrderIndexing extends ShopProcessor

  case object CartTotals extends ShopProcessor
}
