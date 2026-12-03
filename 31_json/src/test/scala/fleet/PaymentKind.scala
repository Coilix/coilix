package dev.coilix.json
package fleet

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

@Enumerated
enum PaymentKind {
  @EnumName(value = "card", aliases = Array("debit")) case Card
  @EnumName("cash") case Cash
  @EnumName("voucher") case Voucher
}
