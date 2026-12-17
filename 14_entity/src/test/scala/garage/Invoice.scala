package dev.coilix.entity
package garage

import dev.coilix.entity.NoDocument

case class Invoice(id: InvoiceId) extends Entity {
  override type Self = Invoice

  override type Id = InvoiceId
}

object Invoice extends EntityType[Invoice, InvoiceId](InvoiceId) {

  override def document: EntityDocument[Invoice] = NoDocument()

  override def legacyNames: List[String] = List("order", "vehicle")
}
