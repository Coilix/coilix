package dev.coilix.cqrs
package shop

import dev.coilix.annotation.Registered
import dev.coilix.common.validation.Validator
import dev.coilix.common.validation.Violation

case class AddProduct(id: String, name: String, price: Int, override val onExist: OnExist = OnExist.Abort)
    extends ShopCreate[Product] {
  override def key(using ShopReader) = id

  override def violations: List[Violation] = AddProduct.validator.violations(this)

  override def create(using ShopReader) = ShopOutcome.set(Product(id, name, price))

  override def update(existing: Product)(using ShopReader) = ShopOutcome.set(existing.copy(price = price))
}

@Registered
object AddProduct extends CommandType[AddProduct, Record] {
  val negativePrice: Violation = Violation("The price is negative")

  val blankName: Violation = Violation("The name is blank")

  val validator: Validator[AddProduct] =
    Validator[AddProduct].test(_.price >= 0)(negativePrice).test(_.name.nonEmpty)(blankName)
}
