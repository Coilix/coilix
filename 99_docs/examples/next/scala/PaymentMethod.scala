package com.example

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated

@Enumerated(ignoreCase = true)
enum PaymentMethod {
  case Card, Transfer
  @EnumName("blik") case Blik
  @EnumOther case Other(name: String)
}
