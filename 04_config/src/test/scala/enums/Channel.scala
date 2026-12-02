package dev.coilix.config
package enums

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated

@Enumerated
enum Channel {
  @EnumName("email") case Email
  @EnumName("sms") case Sms
  @EnumOther case Other(name: String)
}
