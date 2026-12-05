package dev.coilix.cqrs
package shop

case class PutInCart(id: String, item: String, notes: List[String] = Nil) extends ShopUpsert[Cart] {
  override def key(using ShopReader) = id

  override def upsert(before: Option[Cart])(using ShopReader) = {
    val cart = before.fold(Cart(id, List(item)))(existing => existing.copy(items = existing.items :+ item))
    ShopOutcome(Some(cart), notes)
  }
}
