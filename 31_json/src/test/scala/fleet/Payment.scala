package dev.coilix.json
package fleet

import dev.coilix.annotation.Discriminator

sealed trait Payment derives JsonObject {
  @Discriminator def kind: PaymentKind
}

object Payment {
  case class Card(lastDigits: String) extends Payment {
    val kind: PaymentKind.Card.type = PaymentKind.Card
  }

  case object Cash extends Payment {
    val kind: PaymentKind.Cash.type = PaymentKind.Cash
  }
}
