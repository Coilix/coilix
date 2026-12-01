package com.example
package json

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

@Enumerated(ignoreCase = true)
enum ParcelSize {
  @EnumName("small") case Small
  @EnumName(value = "large", aliases = Array("big")) case Large
}
