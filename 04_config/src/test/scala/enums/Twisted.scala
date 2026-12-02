package dev.coilix.config
package enums

import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated

@Enumerated
enum Twisted {
  case Plain
  @EnumOther case Other(code: Int)
}
