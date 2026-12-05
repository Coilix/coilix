package dev.coilix.cqrs
package shop

case class ShopOutcome[+S](after: Option[S], notes: List[String] = Nil) extends Outcome[S] {
  def note(text: String): ShopOutcome[S] = copy(notes = notes :+ text)
}

object ShopOutcome {
  def set[S](state: S): ShopOutcome[S] = ShopOutcome(Some(state))

  val removed: ShopOutcome[Nothing] = ShopOutcome(None)
}
