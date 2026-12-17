package dev.coilix.entity
package garage

import dev.coilix.common.id.IdType
import dev.coilix.common.id.TypeCode

case class InvoiceId(value: String) extends AnyVal with EntityId {
  override type Target = Invoice

  override def entityType: EntityType[Invoice, InvoiceId] = Invoice
}

object InvoiceId extends IdType[InvoiceId](TypeCode(12))
