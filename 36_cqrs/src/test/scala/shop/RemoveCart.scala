package dev.coilix.cqrs
package shop

case class RemoveCart(id: String, quietly: Boolean = false) extends ShopDelete[Cart] {
  override def key(using ShopReader) = id

  override def delete(existing: Cart)(using ShopReader) = ShopOutcome.removed

  override def whenMissing(key: String)(using context: ShopReader, errors: CommandErrors[String, CommandFailure]) =
    if (quietly) ShopOutcome.removed else super.whenMissing(key)
}
