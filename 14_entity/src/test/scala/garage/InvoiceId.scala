package dev.coilix.entity
package garage

import dev.coilix.common.id.TimeOrderedIdType
import dev.coilix.common.id.TypeCode

case class InvoiceId(value: String) extends AnyVal with EntityId {
  override type Target = Invoice

  override def entityType: EntityType[Invoice, InvoiceId] = Invoice
}

object InvoiceId extends TimeOrderedIdType[InvoiceId](TypeCode(12))
